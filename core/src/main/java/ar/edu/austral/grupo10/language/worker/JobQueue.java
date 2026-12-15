package ar.edu.austral.grupo10.language.worker;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.PendingMessage;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Un stream de pedidos visto como una cola: cada mensaje lo toma un solo worker del grupo y sigue
 * pendiente hasta que se confirma. Es la única clase que conoce los comandos de Redis para
 * consumir.
 */
class JobQueue {

    /** Campo de cada mensaje que lleva el JSON. */
    static final String PAYLOAD = "payload";

    /** Campo opcional con el identificador del trabajo, para seguirlo en los logs. */
    static final String REQUEST_ID = "requestId";

    private static final String GROUP = "workers";

    /** Cuánto espera {@link #next()} un mensaje nuevo. */
    static final Duration MAX_WAIT = Duration.ofSeconds(2);

    private static final int ABANDONED_BATCH = 10;

    private final StreamOperations<String, String, String> streams;
    private final String stream;
    private final String consumer;
    private final Duration retryAfter;

    JobQueue(StringRedisTemplate redis, String stream, String consumer, Duration retryAfter) {
        this.streams = redis.opsForStream();
        this.stream = stream;
        this.consumer = consumer;
        this.retryAfter = retryAfter;
    }

    /**
     * Un mensaje entregado a este worker.
     *
     * @param requestId {@code null} si el mensaje no lo trae
     * @param attempt número de entrega, desde 1
     */
    record Delivery(RecordId id, String payload, String requestId, long attempt) {}

    String name() {
        return stream;
    }

    /**
     * Crea el grupo (y el stream) si no existen. Desde 0: incluye lo publicado antes de crearlo.
     */
    void prepare() {
        try {
            streams.createGroup(stream, ReadOffset.from("0"), GROUP);
        } catch (RedisSystemException e) {
            String message = NestedExceptionUtils.getMostSpecificCause(e).getMessage();
            if (message == null || !message.contains("BUSYGROUP")) {
                throw e;
            }
            // El grupo ya existe: lo creó otra réplica o un arranque anterior.
        }
    }

    /** El próximo mensaje. Primero los abandonados; si no hay, espera un rato uno nuevo. */
    Optional<Delivery> next() {
        return nextAbandoned().or(this::nextNew);
    }

    /** Confirma el mensaje y lo borra, así el stream no crece con lo que ya se procesó. */
    void complete(Delivery delivery) {
        streams.acknowledge(stream, GROUP, delivery.id());
        streams.delete(stream, delivery.id());
    }

    // Mensajes que alguien tomó hace más de retryAfter y nunca confirmó. XCLAIM es atómico y vuelve
    // a mirar el tiempo: si dos workers van por el mismo mensaje, se lo queda uno solo.
    private Optional<Delivery> nextAbandoned() {
        for (PendingMessage message :
                streams.pending(stream, GROUP, Range.unbounded(), ABANDONED_BATCH, retryAfter)) {
            List<MapRecord<String, String, String>> claimed =
                    streams.claim(stream, GROUP, consumer, retryAfter, message.getId());
            if (!claimed.isEmpty()) {
                return Optional.of(
                        delivery(claimed.getFirst(), message.getTotalDeliveryCount() + 1));
            }
        }
        return Optional.empty();
    }

    // De a uno: si tomara varios, los que esperan turno parecerían abandonados.
    private Optional<Delivery> nextNew() {
        List<MapRecord<String, String, String>> records =
                streams.read(
                        Consumer.from(GROUP, consumer),
                        StreamReadOptions.empty().count(1).block(MAX_WAIT),
                        StreamOffset.create(stream, ReadOffset.lastConsumed()));
        return records == null || records.isEmpty()
                ? Optional.empty()
                : Optional.of(delivery(records.getFirst(), 1));
    }

    private static Delivery delivery(MapRecord<String, String, String> record, long attempt) {
        Map<String, String> fields = record.getValue();
        return new Delivery(
                record.getId(), fields.getOrDefault(PAYLOAD, ""), fields.get(REQUEST_ID), attempt);
    }
}
