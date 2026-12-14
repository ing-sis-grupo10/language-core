package ar.edu.austral.grupo10.language.worker;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuración de los workers.
 *
 * @param retryAfter cuánto puede pasar un pedido sin confirmarse antes de que lo tome otro worker
 *     ({@code language.worker.retry-after}, por defecto 30 segundos)
 */
@ConfigurationProperties(prefix = "language.worker")
public record WorkerProperties(Duration retryAfter) {

    public WorkerProperties {
        retryAfter = retryAfter == null ? Duration.ofSeconds(30) : retryAfter;
    }

    /**
     * Tiempo máximo de un trabajo. Es menor que {@code retryAfter} para que nadie retome un pedido
     * que otro worker todavía está procesando.
     */
    Duration jobTimeout() {
        return retryAfter.dividedBy(2);
    }
}
