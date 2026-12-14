package ar.edu.austral.grupo10.language.worker;

import java.util.Map;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.json.JsonMapper;

/** Publica en un stream un mensaje con el JSON en el campo {@code payload}. */
class ResultPublisher {

    private final StringRedisTemplate redis;
    private final JsonMapper json;

    ResultPublisher(StringRedisTemplate redis, JsonMapper json) {
        this.redis = redis;
        this.json = json;
    }

    void publish(String stream, Object message) {
        redis.opsForStream()
                .add(stream, Map.of(JobQueue.PAYLOAD, json.writeValueAsString(message)));
    }
}
