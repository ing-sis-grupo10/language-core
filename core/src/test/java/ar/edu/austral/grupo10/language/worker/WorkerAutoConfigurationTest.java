package ar.edu.austral.grupo10.language.worker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.edu.austral.grupo10.language.engine.LanguageEngine;
import ar.edu.austral.grupo10.language.testapp.FakeEngine;
import ar.edu.austral.grupo10.language.web.LanguageAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.redis.core.StringRedisTemplate;

class WorkerAutoConfigurationTest {

    // Puerto sin nadie escuchando: el servicio tiene que arrancar igual.
    private final ApplicationContextRunner service =
            new ApplicationContextRunner()
                    .withConfiguration(
                            AutoConfigurations.of(
                                    LanguageAutoConfiguration.class,
                                    WorkerAutoConfiguration.class,
                                    DataRedisAutoConfiguration.class))
                    .withBean(LanguageEngine.class, FakeEngine::new)
                    .withPropertyValues("spring.data.redis.port=1");

    @Test
    void startsEvenIfRedisIsDown() {
        service.run(context -> assertTrue(context.getBean(LanguageWorker.class).isRunning()));
    }

    @Test
    void withoutRedisInTheClasspathThereAreNoWorkers() {
        service.withClassLoader(new FilteredClassLoader(StringRedisTemplate.class))
                .run(
                        context ->
                                assertEquals(
                                        0,
                                        context.getBeanNamesForType(LanguageWorker.class).length));
    }

    @Test
    void canBeTurnedOff() {
        service.withPropertyValues("language.worker.enabled=false")
                .run(
                        context ->
                                assertEquals(
                                        0,
                                        context.getBeanNamesForType(LanguageWorker.class).length));
    }

    @Test
    void rejectsARetryShorterThanAnExecution() {
        service.withPropertyValues("language.worker.retry-after=8s")
                .run(context -> assertNotNull(context.getStartupFailure()));
    }
}
