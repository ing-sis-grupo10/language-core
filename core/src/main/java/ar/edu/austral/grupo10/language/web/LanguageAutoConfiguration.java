package ar.edu.austral.grupo10.language.web;

import ar.edu.austral.grupo10.language.engine.LanguageEngine;
import ar.edu.austral.grupo10.language.service.ExecutionLimiter;
import ar.edu.austral.grupo10.language.service.LanguageService;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * Registra el contrato en el servicio de lenguaje. Se activa sola cuando el servicio declara un
 * {@link LanguageEngine} como bean: el servicio no escribe controllers ni manejo de errores.
 */
@AutoConfiguration
@ConditionalOnBean(LanguageEngine.class)
@EnableConfigurationProperties(LanguageProperties.class)
public class LanguageAutoConfiguration {

    @Bean
    public ExecutionLimiter languageExecutionLimiter(LanguageProperties properties) {
        return new ExecutionLimiter(properties.executionTimeout());
    }

    @Bean
    public LanguageService languageService(
            LanguageEngine engine, ExecutionLimiter languageExecutionLimiter) {
        return new LanguageService(engine, languageExecutionLimiter);
    }

    @Bean
    public LanguageController languageController(LanguageService languageService) {
        return new LanguageController(languageService);
    }

    @Bean
    public RequestIdFilter languageRequestIdFilter() {
        return new RequestIdFilter();
    }

    @Bean
    public LanguageExceptionHandler languageExceptionHandler() {
        return new LanguageExceptionHandler();
    }
}
