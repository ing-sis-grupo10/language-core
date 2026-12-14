package ar.edu.austral.grupo10.language.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import ar.edu.austral.grupo10.language.engine.Rule;
import ar.edu.austral.grupo10.language.engine.RuleDefinition;
import ar.edu.austral.grupo10.language.engine.Rules;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// cases/rules/<caso>/ con input.json (las reglas que manda el usuario) y expected.json (el valor
// que queda en cada regla del catálogo, o {"error": true} si se rechazan).
class RuleResolverCasesTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static final List<RuleDefinition> CATALOG =
            List.of(
                    RuleDefinition.flag("single_space", "Un espacio", false),
                    RuleDefinition.bool("space_before_colon", "Espacio antes de :", true, false),
                    RuleDefinition.number("indent", "Indentación", true, 2),
                    RuleDefinition.oneOf(
                            "naming",
                            "Nombres",
                            true,
                            List.of("camel_case", "snake_case"),
                            "camel_case"));

    static Stream<Arguments> cases() throws IOException, URISyntaxException {
        Path root = Path.of(RuleResolverCasesTest.class.getResource("/cases/rules").toURI());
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
    void resolvesAsExpected(String name, Path folder) {
        List<Rule> sent =
                JSON.readValue(
                        folder.resolve("input.json").toFile(), new TypeReference<List<Rule>>() {});
        JsonNode expected = JSON.readTree(folder.resolve("expected.json").toFile());

        if (expected.has("error")) {
            assertThrows(InvalidRulesException.class, () -> RuleResolver.resolve(CATALOG, sent));
        } else {
            assertEquals(expected, JSON.valueToTree(values(RuleResolver.resolve(CATALOG, sent))));
        }
    }

    private static Map<String, Object> values(Rules rules) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("single_space", rules.isEnabled("single_space"));
        values.put("space_before_colon", rules.booleanValue("space_before_colon"));
        values.put("indent", rules.numberValue("indent"));
        values.put("naming", rules.enumValue("naming"));
        return values;
    }
}
