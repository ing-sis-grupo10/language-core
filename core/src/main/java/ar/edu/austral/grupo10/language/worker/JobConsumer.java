package ar.edu.austral.grupo10.language.worker;

import ar.edu.austral.grupo10.language.rules.InvalidRulesException;
import ar.edu.austral.grupo10.language.service.ExecutionLimiter;
import ar.edu.austral.grupo10.language.service.InvalidCodeException;
import ar.edu.austral.grupo10.language.service.InvalidRequestException;
import ar.edu.austral.grupo10.language.web.RequestIdFilter;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Procesa los pedidos de una operación, de a uno.
 *
 * <p>El orden es: hacer el trabajo, publicar el resultado y recién ahí confirmar. Si el worker se
 * cae en cualquier punto, el pedido sigue pendiente y lo retoma otro. Lo peor que puede pasar es
 * que un resultado se publique dos veces, y eso es inofensivo: es el mismo, con la misma revisión.
 */
class JobConsumer<J extends Job> {

    static final int MAX_ATTEMPTS = 3;

    private static final Logger LOG = LoggerFactory.getLogger(JobConsumer.class);

    private final JobHandler<J> handler;
    private final JobQueue queue;
    private final ResultPublisher publisher;
    private final ExecutionLimiter limiter;
    private final JsonMapper json;

    JobConsumer(
            JobHandler<J> handler,
            JobQueue queue,
            ResultPublisher publisher,
            ExecutionLimiter limiter,
            JsonMapper json) {
        this.handler = handler;
        this.queue = queue;
        this.publisher = publisher;
        this.limiter = limiter;
        this.json = json;
    }

    void prepare() {
        queue.prepare();
    }

    /** Procesa el próximo pedido, si hay. Solo lanza excepciones si falla Redis. */
    void processNext() {
        queue.next().ifPresent(this::handleIdentified);
    }

    // Los logs y el resultado llevan el mismo identificador que el pedido.
    private void handleIdentified(JobQueue.Delivery delivery) {
        if (delivery.requestId() == null) {
            handle(delivery);
            return;
        }
        try (var ignored = MDC.putCloseable(RequestIdFilter.MDC_KEY, delivery.requestId())) {
            handle(delivery);
        }
    }

    private void handle(JobQueue.Delivery delivery) {
        Optional<J> job = read(delivery);
        if (job.isEmpty()) {
            LOG.error("Se descarta un pedido ilegible de {}: {}", queue.name(), delivery.id());
            queue.complete(delivery);
            return;
        }
        result(job.get(), delivery)
                .ifPresent(
                        result -> {
                            publisher.publish(handler.operation() + "-results", result);
                            queue.complete(delivery);
                            LOG.info("Trabajo de {} terminado", queue.name());
                        });
    }

    private Optional<J> read(JobQueue.Delivery delivery) {
        try {
            return Optional.ofNullable(json.readValue(delivery.payload(), handler.jobType()))
                    .filter(Job::identified);
        } catch (JacksonException e) {
            return Optional.empty();
        }
    }

    // Vacío = no se pudo ahora: no se confirma, y se reintenta cuando vuelva a entregarse.
    private Optional<Object> result(J job, JobQueue.Delivery delivery) {
        if (delivery.attempt() > MAX_ATTEMPTS) {
            return Optional.of(
                    handler.failed(
                            job, "No se pudo procesar después de " + MAX_ATTEMPTS + " intentos"));
        }
        try {
            return Optional.of(limiter.run(() -> process(job), JobConsumer::timeout));
        } catch (RuntimeException e) {
            LOG.warn(
                    "Falló el intento {} de {} en {}",
                    delivery.attempt(),
                    delivery.id(),
                    queue.name(),
                    e);
            return Optional.empty();
        }
    }

    // Estos errores son del pedido: reintentar daría lo mismo, así que se informan enseguida.
    private Object process(J job) {
        try {
            return handler.process(job);
        } catch (InvalidRequestException | InvalidRulesException | InvalidCodeException e) {
            return handler.failed(job, e.getMessage());
        }
    }

    private static Object timeout() {
        throw new IllegalStateException("El trabajo no terminó a tiempo");
    }
}
