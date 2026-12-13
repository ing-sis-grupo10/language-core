package ar.edu.austral.grupo10.language.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

// Prueba la implementación por defecto de test(): ejecutar y comparar las salidas exactas.
class LanguageEngineTest {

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
            public ExecutionResult execute(String content, String version, List<String> inputs) {
                return result;
            }
        };
    }

    @Test
    void passesWhenOutputsMatch() {
        TestResult result =
                engineThatReturns(ExecutionResult.success(List.of("2")))
                        .test("", "1", List.of(), List.of("2"));
        assertTrue(result.passed());
        assertEquals(List.of("2"), result.outputs());
    }

    @Test
    void failsWhenOutputsDiffer() {
        assertFalse(
                engineThatReturns(ExecutionResult.success(List.of("2")))
                        .test("", "1", List.of(), List.of("3"))
                        .passed());
    }

    @Test
    void failsWhenExecutionFailsEvenIfOutputsMatch() {
        TestResult result =
                engineThatReturns(ExecutionResult.failure(List.of("2"), "boom"))
                        .test("", "1", List.of(), List.of("2"));
        assertFalse(result.passed());
        assertEquals("boom", result.error());
    }
}
