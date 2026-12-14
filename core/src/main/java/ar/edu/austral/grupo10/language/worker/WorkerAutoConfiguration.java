package ar.edu.austral.grupo10.language.worker;

import ar.edu.austral.grupo10.language.engine.LanguageInfo;
import ar.edu.austral.grupo10.language.service.ExecutionLimiter;
import ar.edu.austral.grupo10.language.service.LanguageService;
import ar.edu.austral.grupo10.language.web.LanguageAutoConfiguration;
import ar.edu.austral.grupo10.language.web.LanguageProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Registra los workers. Se activa sola cuando el servicio tiene {@code
 * spring-boot-starter-data-redis}; sin esa dependencia, el servicio solo responde por HTTP. Se
 * apaga con {@code language.worker.enabled=false}.
 */
@AutoConfiguration(
        after = LanguageAutoConfiguration.class,
        afterName = "org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration")
@ConditionalOnClass(StringRedisTemplate.class)
@ConditionalOnBean({LanguageService.class, StringRedisTemplate.class})
@ConditionalOnProperty(name = "language.worker.enabled", matchIfMissing = true)
@EnableConfigurationProperties(WorkerProperties.class)
public class WorkerAutoConfiguration {

    @Bean
    public LintJobHandler languageLintJobHandler(LanguageService service) {
        return new LintJobHandler(service);
    }

    @Bean
    public FormatJobHandler languageFormatJobHandler(LanguageService service) {
        return new FormatJobHandler(service);
    }

    @Bean
    public TestJobHandler languageTestJobHandler(LanguageService service) {
        return new TestJobHandler(service);
    }

    // No es candidato por defecto: quien pide un ExecutionLimiter sin más recibe el de /execute.
    @Bean(defaultCandidate = false)
    public ExecutionLimiter languageJobLimiter(
            WorkerProperties worker, LanguageProperties language) {
        if (language.executionTimeout().compareTo(worker.jobTimeout()) >= 0) {
            throw new IllegalStateException(
                    "language.worker.retry-after tiene que ser más del doble de"
                            + " language.execution-timeout");
        }
        return new ExecutionLimiter(worker.jobTimeout());
    }

    @Bean
    public LanguageWorker languageWorker(
            LanguageService service,
            StringRedisTemplate redis,
            WorkerProperties properties,
            @Qualifier("languageJobLimiter") ExecutionLimiter languageJobLimiter,
            ObjectProvider<JobHandler<?>> handlers) {
        LanguageInfo info = service.info();
        JsonMapper json = JsonMapper.builder().build();
        ResultPublisher publisher = new ResultPublisher(redis, json);
        // Único por arranque: dos réplicas nunca comparten nombre dentro del grupo.
        String consumerName = UUID.randomUUID().toString();

        List<JobConsumer<?>> consumers = new ArrayList<>();
        handlers.orderedStream()
                .forEach(
                        handler -> {
                            JobQueue queue =
                                    new JobQueue(
                                            redis,
                                            handler.operation() + "-requests." + info.language(),
                                            consumerName,
                                            properties.retryAfter());
                            consumers.add(
                                    new JobConsumer<>(
                                            handler, queue, publisher, languageJobLimiter, json));
                        });

        VersionAnnouncement version =
                new VersionAnnouncement(info.language(), info.implementationVersion());
        return new LanguageWorker(
                consumers,
                () -> publisher.publish("language-versions", version),
                // Lo que puede tardar un consumidor en soltar la cola: una espera más un trabajo.
                JobQueue.MAX_WAIT.plus(properties.jobTimeout()));
    }
}
