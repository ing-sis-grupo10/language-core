package ar.edu.austral.grupo10.language.live;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.edu.austral.grupo10.language.engine.Console;
import ar.edu.austral.grupo10.language.engine.LanguageEngine;
import ar.edu.austral.grupo10.language.testapp.FakeEngine;
import ar.edu.austral.grupo10.language.testapp.TestApplication;
import java.net.URI;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

// Con un servidor y un cliente de verdad: lo que se prueba es el ida y vuelta de los mensajes.
@SpringBootTest(
        classes = TestApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"language.worker.enabled=false", "language.live-timeout=2s"})
@Import(LiveExecutionTest.Engine.class)
class LiveExecutionTest {

    private static final String CLOSED = "closed";
    private static final CountDownLatch INTERRUPTED = new CountDownLatch(1);

    @LocalServerPort private int port;

    private final BlockingQueue<String> received = new LinkedBlockingQueue<>();
    private WebSocketSession session;

    // "wait" espera un input y avisa si lo interrumpen.
    @TestConfiguration
    static class Engine {
        @Bean
        @Primary
        LanguageEngine waitingEngine() {
            return new FakeEngine() {
                @Override
                public Optional<String> run(String content, String version, Console console) {
                    if (!"wait".equals(content)) {
                        return super.run(content, version, console);
                    }
                    try {
                        console.read("nunca llega");
                    } finally {
                        INTERRUPTED.countDown();
                    }
                    return Optional.empty();
                }
            };
        }
    }

    @BeforeEach
    void connect() throws Exception {
        TextWebSocketHandler client =
                new TextWebSocketHandler() {
                    @Override
                    protected void handleTextMessage(WebSocketSession from, TextMessage message) {
                        received.add(message.getPayload());
                    }

                    @Override
                    public void afterConnectionClosed(WebSocketSession from, CloseStatus status) {
                        received.add(CLOSED + " " + status.getCode());
                    }
                };
        session =
                new StandardWebSocketClient()
                        .execute(
                                client,
                                new WebSocketHttpHeaders(),
                                URI.create("ws://localhost:" + port + "/run"))
                        .get(5, TimeUnit.SECONDS);
    }

    @AfterEach
    void disconnect() throws Exception {
        session.close();
    }

    @Test
    void asksForEachInputWhenItIsNeeded() throws Exception {
        send("{\"type\":\"start\",\"content\":\"ask ask\",\"version\":\"1.1\"}");

        assertNext("output", "out:ask ask");
        assertNext("input", "nombre");
        assertTrue(received.isEmpty());
        send("{\"type\":\"input\",\"value\":\"Ana\"}");
        assertNext("output", "Ana");
        assertNext("input", "nombre");
        send("{\"type\":\"input\",\"value\":\"\"}");
        assertNext("output", "");
        assertEnd("null", "null");
        assertEquals("closed 1000", next());
    }

    @Test
    void aTestUsesItsInputsAndSaysIfItPassed() throws Exception {
        send(test("[\"Ana\"]", "[\"out:ask\",\"Ana\"]"));

        assertNext("output", "out:ask");
        assertNext("output", "Ana");
        assertEnd("null", "true");
    }

    @Test
    void aTestWithOtherOutputsFails() throws Exception {
        send(test("[\"Ana\"]", "[\"otra cosa\"]"));

        next();
        next();
        assertEnd("null", "false");
    }

    @Test
    void aTestWithoutEnoughInputsFails() throws Exception {
        send(test("[]", "[\"out:ask\"]"));

        assertNext("output", "out:ask");
        assertEnd("\"Faltan inputs para: nombre\"", "false");
    }

    @Test
    void invalidCodeIsNotExecuted() throws Exception {
        start("ab!");

        assertEnd("\"Línea 1, columna 3: Símbolo inesperado '!'\"", "null");
    }

    @Test
    void anUnsupportedVersionIsReported() throws Exception {
        send("{\"type\":\"start\",\"content\":\"x\",\"version\":\"9\"}");

        assertTrue(next().contains("La versión 9 no está soportada"));
    }

    @Test
    void aRuntimeErrorKeepsThePreviousOutputs() throws Exception {
        start("fail");

        assertNext("output", "antes");
        assertEnd("\"Falló la ejecución\"", "null");
    }

    @Test
    void anEngineErrorDoesNotShowDetails() throws Exception {
        start("crash");

        assertEnd("\"Error interno\"", "null");
    }

    @Test
    void stopsWhenTheTimeIsOver() throws Exception {
        start("ask");

        assertNext("output", "out:ask");
        assertNext("input", "nombre");
        assertEnd("\"Tiempo de ejecución excedido\"", "null");
    }

    @Test
    void stopsWhenTheClientLeaves() throws Exception {
        start("wait");
        assertNext("input", "nunca llega");

        session.close();

        assertTrue(INTERRUPTED.await(1, TimeUnit.SECONDS));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "no es json",
                "null",
                "{}",
                "{\"type\":\"input\",\"value\":\"antes de empezar\"}"
            })
    void rejectsWhatItDoesNotUnderstand(String message) throws Exception {
        send(message);

        assertEquals("closed 1007", next());
    }

    private void start(String content) throws Exception {
        send("{\"type\":\"start\",\"content\":\"" + content + "\",\"version\":\"1.1\"}");
    }

    private static String test(String inputs, String expectedOutputs) {
        return "{\"type\":\"start\",\"content\":\"ask\",\"version\":\"1.1\",\"inputs\":"
                + inputs
                + ",\"expectedOutputs\":"
                + expectedOutputs
                + "}";
    }

    private void send(String message) throws Exception {
        session.sendMessage(new TextMessage(message));
    }

    private String next() throws InterruptedException {
        String message = received.poll(5, TimeUnit.SECONDS);
        assertNotNull(message, "No llegó ningún mensaje");
        return message;
    }

    private void assertNext(String type, String text) throws InterruptedException {
        assertEquals(
                "{\"type\":\"%s\",\"text\":\"%s\",\"error\":null,\"passed\":null}"
                        .formatted(type, text),
                next());
    }

    private void assertEnd(String error, String passed) throws InterruptedException {
        assertEquals(
                "{\"type\":\"end\",\"text\":null,\"error\":%s,\"passed\":%s}"
                        .formatted(error, passed),
                next());
    }
}
