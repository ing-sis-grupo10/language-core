package ar.edu.austral.grupo10.language.web;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuración de language-core en el {@code application.yaml} del servicio de lenguaje.
 *
 * @param executionTimeout tiempo máximo de {@code /execute} y {@code /test} ({@code
 *     language.execution-timeout}, por defecto 5 segundos)
 */
@ConfigurationProperties(prefix = "language")
public record LanguageProperties(Duration executionTimeout) {

    public LanguageProperties {
        executionTimeout = executionTimeout == null ? Duration.ofSeconds(5) : executionTimeout;
    }
}
