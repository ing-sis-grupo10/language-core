package ar.edu.austral.grupo10.language.live;

import ar.edu.austral.grupo10.language.engine.Problem;
import ar.edu.austral.grupo10.language.engine.TestResult;
import ar.edu.austral.grupo10.language.service.ExecutionLimiter;
import ar.edu.austral.grupo10.language.service.InvalidCodeException;
import ar.edu.austral.grupo10.language.service.InvalidRequestException;
import ar.edu.austral.grupo10.language.service.LanguageService;
import ar.edu.austral.grupo10.language.web.RequestIdFilter;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Ejecuta código en vivo: una conexión es una ejecución. Cada una corre en su propio hilo, así el
 * que recibe los mensajes queda libre para entregarle los inputs.
 */
public class LiveExecutionHandler extends TextWebSocketHandler implements AutoCloseable {

    static final String TIMEOUT_MESSAGE = "Tiempo de ejecución excedido";

    private static final Logger LOG = LoggerFactory.getLogger(LiveExecutionHandler.class);
    private static final int MAX_MESSAGE_BYTES = 1024 * 1024;

    private final LanguageService service;
    private final ExecutionLimiter limiter;
    private final JsonMapper json;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final Map<String, Run> runs = new ConcurrentHashMap<>();

    public LiveExecutionHandler(LanguageService service, ExecutionLimiter limiter) {
        this.service = service;
        this.limiter = limiter;
        this.json = JsonMapper.builder().build();
    }

    private record Run(LiveConsole console, Future<?> task) {}

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        session.setTextMessageSizeLimit(MAX_MESSAGE_BYTES);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message)
            throws IOException {
        ClientMessage content = read(message);
        Run run = runs.get(session.getId());
        if (content != null && ClientMessage.START.equals(content.type()) && run == null) {
            start(session, content);
        } else if (content != null
                && ClientMessage.INPUT.equals(content.type())
                && content.value() != null
                && run != null) {
            run.console().answer(content.value());
        } else {
            session.close(CloseStatus.BAD_DATA);
        }
    }

    /** Si el cliente se va, la ejecución se corta. */
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Run run = runs.remove(session.getId());
        if (run != null) {
            run.task().cancel(true);
        }
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }

    // Los mensajes de una conexión llegan de a uno: no hay dos start a la vez.
    private void start(WebSocketSession session, ClientMessage request) {
        LiveConsole console = new LiveConsole(message -> send(session, message));
        Future<?> task = executor.submit(() -> execute(session, request, console));
        runs.put(session.getId(), new Run(console, task));
        // Si se desconectó justo antes de anotarla, nadie más la va a cortar.
        if (!session.isOpen()) {
            afterConnectionClosed(session, CloseStatus.NORMAL);
        }
    }

    private void execute(WebSocketSession session, ClientMessage request, LiveConsole console) {
        String requestId = session.getHandshakeHeaders().getFirst(RequestIdFilter.HEADER);
        try (var ignored = MDC.putCloseable(RequestIdFilter.MDC_KEY, requestId)) {
            send(session, result(request, console));
            session.close(CloseStatus.NORMAL);
            LOG.info("Ejecución en vivo terminada");
        } catch (DisconnectedException | IOException e) {
            LOG.info("Ejecución en vivo cortada: se fue el cliente");
        }
    }

    private ServerMessage result(ClientMessage request, LiveConsole console) {
        try {
            return limiter.run(
                    () -> run(request, console), () -> ServerMessage.end(TIMEOUT_MESSAGE, null));
        } catch (IllegalStateException e) {
            if (Thread.currentThread().isInterrupted()
                    || e.getCause() instanceof DisconnectedException) {
                throw new DisconnectedException(e);
            }
            LOG.error("Falló una ejecución en vivo", e);
            return ServerMessage.end("Error interno", null);
        }
    }

    private ServerMessage run(ClientMessage request, LiveConsole console) {
        try {
            if (request.isTest()) {
                TestResult result =
                        service.runTest(
                                request.content(),
                                request.version(),
                                request.inputs(),
                                request.expectedOutputs(),
                                console::print);
                return ServerMessage.end(result.error(), result.passed());
            }
            String error = service.run(request.content(), request.version(), console).orElse(null);
            return ServerMessage.end(error, null);
        } catch (InvalidCodeException e) {
            return ServerMessage.end(describe(e), null);
        } catch (InvalidRequestException e) {
            return ServerMessage.end(e.getMessage(), null);
        }
    }

    private static String describe(InvalidCodeException e) {
        return e.errors().stream()
                .map(LiveExecutionHandler::describe)
                .collect(Collectors.joining("\n"));
    }

    private static String describe(Problem problem) {
        return "Línea %d, columna %d: %s"
                .formatted(problem.line(), problem.column(), problem.message());
    }

    private ClientMessage read(TextMessage message) {
        try {
            return json.readValue(message.getPayload(), ClientMessage.class);
        } catch (JacksonException e) {
            return null;
        }
    }

    private void send(WebSocketSession session, ServerMessage message) {
        try {
            session.sendMessage(new TextMessage(json.writeValueAsString(message)));
        } catch (IOException | IllegalStateException e) {
            throw new DisconnectedException(e);
        }
    }
}
