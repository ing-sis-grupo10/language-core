package ar.edu.austral.grupo10.language.worker;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ar.edu.austral.grupo10.language.testapp.TestApplication;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// Corre contra un Redis real: lo que se prueba es justamente cómo se comportan los streams.
// Los casos están en src/test/resources/cases/worker/<caso>/ con input.json (stream y pedido) y
// expected.json (stream y resultado). Para agregar un caso alcanza con crear la carpeta.
@SpringBootTest(
        classes = TestApplication.class,
        properties = {"language.execution-timeout=300ms", "language.worker.retry-after=1s"})
@Testcontainers(disabledWithoutDocker = true)
class WorkerTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String LINT = "lint-requests.fake";
    private static final String TEST = "test-requests.fake";

    @Container @ServiceConnection
    static final GenericContainer<?> REDIS =
            new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @Autowired private LanguageWorker worker;

    private RedisStreams streams;

    @Autowired
    void connect(StringRedisTemplate redis) {
        streams = new RedisStreams(redis);
    }

    @BeforeEach
    void clean() {
        worker.start();
        streams.delete("lint-results", "format-results", "test-results");
    }

    static Stream<Arguments> cases() throws IOException, URISyntaxException {
        Path root = Path.of(WorkerTest.class.getResource("/cases/worker").toURI());
        try (Stream<Path> folders = Files.list(root)) {
            List<Arguments> cases =
                    folders.sorted()
                            .map(folder -> Arguments.of(folder.toFile().getName(), folder))
                            .toList();
            return cases.stream();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void publishesTheExpectedResult(String name, Path folder) throws Exception {
        JsonNode input = JSON.readTree(folder.resolve("input.json").toFile());
        JsonNode expected = JSON.readTree(folder.resolve("expected.json").toFile());

        streams.publish(input.get("stream").asString(), input.get("message").toString());

        String result = streams.await(expected.get("stream").asString(), 1).getFirst();
        JSONAssert.assertEquals(expected.get("message").toString(), result, JSONCompareMode.STRICT);
        streams.awaitEmpty(input.get("stream").asString());
    }

    @Test
    void theResultKeepsTheIdOfTheRequest() throws Exception {
        streams.publish(LINT, lintJob(1), "abc-123");

        streams.await("lint-results", 1);

        assertEquals("abc-123", streams.requestId("lint-results"));
    }

    @Test
    void announcesItsVersionOnStart() throws Exception {
        String announcement = streams.await("language-versions", 1).getFirst();
        JSONAssert.assertEquals(
                "{\"language\":\"fake\",\"implementationVersion\":\"0.1.0\"}",
                announcement,
                JSONCompareMode.STRICT);
    }

    @Test
    void aJobLeftByADeadWorkerIsFinishedByAnother() throws Exception {
        worker.stop();
        streams.publish(LINT, lintJob(1));
        streams.takeAndDie(LINT);
        assertEquals(1, streams.pending(LINT));

        worker.start();

        assertEquals(1, snippetId(streams.await("lint-results", 1).getFirst()));
        streams.awaitEmpty(LINT);
    }

    @Test
    void jobsPublishedWhileNobodyIsListeningAreNotLost() throws Exception {
        worker.stop();
        streams.publish(LINT, lintJob(1));
        streams.publish(LINT, lintJob(2));

        worker.start();

        assertEquals(2, streams.await("lint-results", 2).size());
    }

    @Test
    void aJobThatAlwaysBreaksIsMarkedAsFailedAndTheRestContinue() throws Exception {
        streams.publish(TEST, testJob(1, "crash"));
        streams.publish(TEST, testJob(2, "x"));

        List<String> results = streams.await("test-results", 2);

        // El segundo no espera los reintentos del primero.
        assertEquals(2, snippetId(results.get(0)));
        assertEquals(1, snippetId(results.get(1)));
        assertEquals(
                "No se pudo procesar después de 3 intentos",
                JSON.readTree(results.get(1)).get("error").asString());
        streams.awaitEmpty(TEST);
    }

    @Test
    void anUnreadableJobIsDiscardedAndTheRestContinue() throws Exception {
        streams.publish(LINT, "esto no es json");
        streams.publish(LINT, "null");
        streams.publish(LINT, "{\"content\":\"sin snippetId\"}");
        streams.publish(LINT, lintJob(1));

        assertEquals(1, snippetId(streams.await("lint-results", 1).getFirst()));
        streams.awaitEmpty(LINT);
    }

    @Test
    void recoversWhenRedisComesBackEmpty() throws Exception {
        streams.delete(LINT);
        streams.publish(LINT, lintJob(1));

        assertEquals(1, snippetId(streams.await("lint-results", 1).getFirst()));
    }

    @Test
    void replicasShareTheJobsWithoutRepeatingThem() throws Exception {
        int jobs = 200;
        try (ConfigurableApplicationContext replica = secondReplica()) {
            IntStream.rangeClosed(1, jobs).forEach(id -> streams.publish(LINT, lintJob(id)));

            List<String> results = streams.await("lint-results", jobs);
            streams.awaitEmpty(LINT);

            assertEquals(jobs, results.size());
            assertEquals(jobs, results.stream().mapToInt(WorkerTest::snippetId).distinct().count());
        }
    }

    private static ConfigurableApplicationContext secondReplica() {
        return new SpringApplicationBuilder(TestApplication.class)
                .web(WebApplicationType.NONE)
                .properties(
                        "spring.data.redis.host=" + REDIS.getHost(),
                        "spring.data.redis.port=" + REDIS.getMappedPort(6379))
                .run();
    }

    private static String lintJob(int id) {
        return "{\"snippetId\":\"%d\",\"revision\":1,\"content\":\"x\",\"version\":\"1.1\"}"
                .formatted(id);
    }

    private static String testJob(int id, String content) {
        return ("{\"snippetId\":\"%d\",\"testId\":\"t\",\"revision\":1,\"content\":\"%s\","
                        + "\"version\":\"1.1\"}")
                .formatted(id, content);
    }

    private static int snippetId(String result) {
        return JSON.readTree(result).get("snippetId").asInt();
    }
}
