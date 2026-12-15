package ar.edu.austral.grupo10.language.worker;

import ar.edu.austral.grupo10.language.web.RequestIdFilter;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.MDC;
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
        Map<String, String> fields = new HashMap<>();
        fields.put(JobQueue.PAYLOAD, json.writeValueAsString(message));
        String requestId = MDC.get(RequestIdFilter.MDC_KEY);
        if (requestId != null) {
            fields.put(JobQueue.REQUEST_ID, requestId);
        }
        redis.opsForStream().add(stream, fields);
    }
}
