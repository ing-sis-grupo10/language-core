package ar.edu.austral.grupo10.language.engine;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Las reglas que recibe un engine: ya validadas contra el catálogo y completas, así que pedir una
 * regla del catálogo nunca falla. Pedir una regla que no existe es un error de programación del
 * engine.
 */
public final class Rules {

    private final Map<String, Rule> byName;

    private Rules(Map<String, Rule> byName) {
        this.byName = byName;
    }

    /** Las reglas tienen que tener nombres distintos (language-core lo valida antes). */
    public static Rules of(List<Rule> rules) {
        return new Rules(
                rules.stream()
                        .collect(Collectors.toUnmodifiableMap(Rule::name, Function.identity())));
    }

    public boolean isEnabled(String name) {
        return get(name).enabled();
    }

    public boolean booleanValue(String name) {
        return (Boolean) get(name).value();
    }

    public int numberValue(String name) {
        return (Integer) get(name).value();
    }

    public String enumValue(String name) {
        return (String) get(name).value();
    }

    private Rule get(String name) {
        Rule rule = byName.get(name);
        if (rule == null) {
            throw new IllegalArgumentException("La regla " + name + " no está en el catálogo");
        }
        return rule;
    }
}
