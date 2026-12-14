package ar.edu.austral.grupo10.language.testapp;

import ar.edu.austral.grupo10.language.engine.ExecutionResult;
import ar.edu.austral.grupo10.language.engine.LanguageEngine;
import ar.edu.austral.grupo10.language.engine.LanguageInfo;
import ar.edu.austral.grupo10.language.engine.Problem;
import ar.edu.austral.grupo10.language.engine.RuleDefinition;
import ar.edu.austral.grupo10.language.engine.Rules;
import java.util.ArrayList;
import java.util.List;

/**
 * Un lenguaje de mentira para probar language-core sin depender de ningún lenguaje real.
 *
 * <ul>
 *   <li>Un "!" en el código es un error de sintaxis.
 *   <li>Lint: "no_print" marca cada "print"; "max_length" marca el código más largo que su valor.
 *   <li>Formato: indenta con "indent" espacios.
 *   <li>Ejecución: "sleep" no termina a tiempo, "crash" rompe el engine, "fail" es un error de
 *       ejecución; cualquier otro código devuelve "out:código" seguido de los inputs.
 * </ul>
 */
public class FakeEngine implements LanguageEngine {

    @Override
    public LanguageInfo info() {
        return new LanguageInfo("fake", List.of("1.0", "1.1"), "1.1", "0.1.0", "fake");
    }

    @Override
    public List<RuleDefinition> lintRules(String version) {
        List<RuleDefinition> rules = new ArrayList<>();
        rules.add(RuleDefinition.flag("no_print", "Prohíbe print", true));
        rules.add(RuleDefinition.number("max_length", "Largo máximo", false, 80));
        if (version.equals("1.1")) {
            rules.add(
                    RuleDefinition.oneOf(
                            "naming",
                            "Nombres",
                            true,
                            List.of("camel_case", "snake_case"),
                            "camel_case"));
        }
        return rules;
    }

    @Override
    public List<RuleDefinition> formatRules(String version) {
        return List.of(
                RuleDefinition.number("indent", "Indentación", true, 2),
                RuleDefinition.bool("trim", "Quitar espacios", true, true));
    }

    @Override
    public List<Problem> validate(String content, String version) {
        int index = content.indexOf('!');
        return index < 0
                ? List.of()
                : List.of(Problem.syntax("Símbolo inesperado '!'", 1, index + 1));
    }

    @Override
    public List<Problem> lint(String content, String version, Rules rules) {
        List<Problem> violations = new ArrayList<>();
        int print = content.indexOf("print");
        if (rules.isEnabled("no_print") && print >= 0) {
            violations.add(Problem.lint("no_print", "No se permite print", 1, print + 1));
        }
        if (rules.isEnabled("max_length") && content.length() > rules.numberValue("max_length")) {
            violations.add(Problem.lint("max_length", "Código demasiado largo", 1, 1));
        }
        return violations;
    }

    @Override
    public String format(String content, String version, Rules rules) {
        String body = rules.booleanValue("trim") ? content.strip() : content;
        int indent = rules.isEnabled("indent") ? rules.numberValue("indent") : 0;
        return " ".repeat(indent) + body;
    }

    @Override
    public ExecutionResult execute(String content, String version, List<String> inputs) {
        switch (content) {
            case "sleep" -> sleep();
            case "crash" -> throw new IllegalStateException("El engine se rompió");
            case "fail" -> {
                return ExecutionResult.failure(List.of("antes"), "Falló la ejecución");
            }
            default -> {
                // sigue abajo
            }
        }
        List<String> outputs = new ArrayList<>();
        outputs.add("out:" + content);
        outputs.addAll(inputs);
        return ExecutionResult.success(outputs);
    }

    private static void sleep() {
        try {
            Thread.sleep(10_000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
