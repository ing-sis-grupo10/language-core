package ar.edu.austral.grupo10.language.live;

import ar.edu.austral.grupo10.language.service.ExecutionLimiter;
import ar.edu.austral.grupo10.language.service.LanguageService;
import ar.edu.austral.grupo10.language.web.LanguageAutoConfiguration;
import ar.edu.austral.grupo10.language.web.LanguageProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;

/**
 * Agrega la ejecución en vivo, en el WebSocket {@code /run}. Se activa sola cuando el servicio
 * tiene {@code spring-boot-starter-websocket}.
 */
@AutoConfiguration(after = LanguageAutoConfiguration.class)
@ConditionalOnClass(WebSocketConfigurer.class)
@ConditionalOnBean(LanguageService.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableWebSocket
public class LiveAutoConfiguration {

    // No es candidato por defecto: quien pide un ExecutionLimiter sin más recibe el de /execute.
    @Bean(defaultCandidate = false)
    public ExecutionLimiter languageLiveLimiter(LanguageProperties properties) {
        return new ExecutionLimiter(properties.liveTimeout());
    }

    @Bean
    public LiveExecutionHandler languageLiveExecutionHandler(
            LanguageService service,
            @Qualifier("languageLiveLimiter") ExecutionLimiter languageLiveLimiter) {
        return new LiveExecutionHandler(service, languageLiveLimiter);
    }

    @Bean
    public WebSocketConfigurer languageLiveEndpoint(LiveExecutionHandler handler) {
        return registry -> registry.addHandler(handler, "/run");
    }
}
