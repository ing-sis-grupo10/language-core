package ar.edu.austral.grupo10.language.worker;

import static org.junit.jupiter.api.Assertions.fail;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

/** Lo que haría Snippet Service con los streams, y las formas de romperlos. */
class RedisStreams {

    private static final Duration LIMIT = Duration.ofSeconds(20);

    private final StringRedisTemplate redis;
    private final StreamOperations<String, String, String> streams;

    RedisStreams(StringRedisTemplate redis) {
        this.redis = redis;
        this.streams = redis.opsForStream();
    }

    void publish(String stream, String message) {
        streams.add(stream, Map.of("payload", message));
    }

    void publish(String stream, String message, String requestId) {
        streams.add(stream, Map.of("payload", message, "requestId", requestId));
    }

    /** El identificador que trae el primer mensaje del stream. */
    String requestId(String stream) {
        return streams.range(stream, Range.unbounded()).getFirst().getValue().get("requestId");
    }

    /** Los primeros {@code count} mensajes del stream, esperando a que aparezcan. */
    List<String> await(String stream, int count) throws InterruptedException {
        long end = System.nanoTime() + LIMIT.toNanos();
        while (System.nanoTime() < end) {
            List<String> messages = messages(stream);
            if (messages.size() >= count) {
                return messages;
            }
            Thread.sleep(50);
        }
        return fail("Se esperaban " + count + " mensajes en " + stream + ": " + messages(stream));
    }

    /** Espera a que no quede nada por procesar: ni en el stream ni pendiente de confirmar. */
    void awaitEmpty(String stream) throws InterruptedException {
        long end = System.nanoTime() + LIMIT.toNanos();
        while (System.nanoTime() < end) {
            if (messages(stream).isEmpty() && pending(stream) == 0) {
                return;
            }
            Thread.sleep(50);
        }
        fail("Quedaron mensajes en " + stream + ": " + messages(stream));
    }

    /** Un worker que toma un pedido y se cae antes de confirmarlo. */
    void takeAndDie(String stream) {
        streams.read(
                Consumer.from("workers", "worker-caido"),
                StreamOffset.create(stream, ReadOffset.lastConsumed()));
    }

    long pending(String stream) {
        return streams.pending(stream, "workers").getTotalPendingMessages();
    }

    void delete(String... names) {
        redis.delete(List.of(names));
    }

    private List<String> messages(String stream) {
        return streams.range(stream, Range.unbounded()).stream()
                .map(record -> record.getValue().get("payload"))
                .toList();
    }
}
