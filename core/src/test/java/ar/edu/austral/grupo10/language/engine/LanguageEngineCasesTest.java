package ar.edu.austral.grupo10.language.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// Prueba la implementación por defecto de test(). cases/engine/<caso>/ con input.json (lo que
// devolvió la ejecución y las salidas esperadas) y expected.json (el resultado del test).
class LanguageEngineCasesTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    static Stream<Arguments> cases() throws IOException, URISyntaxException {
        Path root = Path.of(LanguageEngineCasesTest.class.getResource("/cases/engine").toURI());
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
    void testsAsExpected(String name, Path folder) {
        JsonNode input = JSON.readTree(folder.resolve("input.json").toFile());
        JsonNode expected = JSON.readTree(folder.resolve("expected.json").toFile());

        List<String> outputs = strings(input.get("outputs"));
        ExecutionResult execution =
                input.get("error").isNull()
                        ? ExecutionResult.success(outputs)
                        : ExecutionResult.failure(outputs, input.get("error").asString());

        TestResult result =
                engineThatReturns(execution)
                        .test(
                                "",
                                "1",
                                List.of(),
                                strings(input.get("expectedOutputs")),
                                output -> {});

        assertEquals(expected, JSON.valueToTree(result));
    }

    private static List<String> strings(JsonNode array) {
        List<String> values = new ArrayList<>();
        array.forEach(node -> values.add(node.asString()));
        return values;
    }

    private static LanguageEngine engineThatReturns(ExecutionResult result) {
        return new LanguageEngine() {
            @Override
            public LanguageInfo info() {
                return new LanguageInfo("fake", List.of("1"), "1", "1");
            }

            @Override
            public List<RuleDefinition> lintRules(String version) {
                return List.of();
            }

            @Override
            public List<RuleDefinition> formatRules(String version) {
                return List.of();
            }

            @Override
            public List<Problem> validate(String content, String version) {
                return List.of();
            }

            @Override
            public List<Problem> lint(String content, String version, Rules rules) {
                return List.of();
            }

            @Override
            public String format(String content, String version, Rules rules) {
                return content;
            }

            @Override
            public Optional<String> run(String content, String version, Console console) {
                result.outputs().forEach(console::print);
                return Optional.ofNullable(result.error());
            }
        };
    }
}
