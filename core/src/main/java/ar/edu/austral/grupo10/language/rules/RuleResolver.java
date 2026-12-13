package ar.edu.austral.grupo10.language.rules;

import ar.edu.austral.grupo10.language.engine.Rule;
import ar.edu.austral.grupo10.language.engine.RuleDefinition;
import ar.edu.austral.grupo10.language.engine.RuleType;
import ar.edu.austral.grupo10.language.engine.Rules;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Valida las reglas de un pedido contra el catálogo del lenguaje y las completa con los valores por
 * defecto. Es igual para todos los lenguajes: así ninguno tiene que validar reglas a mano.
 */
public final class RuleResolver {

    private RuleResolver() {}

    /**
     * Reglas listas para el engine.
     *
     * <ul>
     *   <li>Una regla que no vino toma el valor del catálogo.
     *   <li>Una regla con {@code value: null} (salvo las flag) toma el valor por defecto del
     *       catálogo: así un cliente puede enviar solo {@code { name, enabled }}.
     *   <li>Una regla desconocida o repetida, o un valor que no corresponde a su tipo, es un error.
     * </ul>
     *
     * @throws InvalidRulesException si las reglas no cumplen el catálogo
     */
    public static Rules resolve(List<RuleDefinition> catalog, List<Rule> requested) {
        Map<String, RuleDefinition> definitions = new HashMap<>();
        catalog.forEach(definition -> definitions.put(definition.name(), definition));

        Map<String, Rule> resolved = new HashMap<>();
        for (Rule rule : requested) {
            RuleDefinition definition = definitions.get(rule.name());
            if (definition == null) {
                throw new InvalidRulesException("La regla " + rule.name() + " no existe");
            }
            if (resolved.containsKey(rule.name())) {
                throw new InvalidRulesException("La regla " + rule.name() + " está repetida");
            }
            resolved.put(rule.name(), withValidValue(definition, rule));
        }
        for (RuleDefinition definition : catalog) {
            resolved.computeIfAbsent(
                    definition.name(),
                    name -> new Rule(name, definition.enabled(), definition.value()));
        }
        return Rules.of(List.copyOf(resolved.values()));
    }

    private static Rule withValidValue(RuleDefinition definition, Rule rule) {
        if (rule.value() == null && definition.type() != RuleType.FLAG) {
            return new Rule(rule.name(), rule.enabled(), definition.value());
        }
        if (!definition.accepts(rule.value())) {
            throw new InvalidRulesException(
                    "El valor "
                            + rule.value()
                            + " no es válido para la regla "
                            + rule.name()
                            + " ("
                            + describe(definition)
                            + ")");
        }
        return rule;
    }

    private static String describe(RuleDefinition definition) {
        return switch (definition.type()) {
            case FLAG -> "no lleva valor";
            case BOOLEAN -> "se espera true o false";
            case NUMBER -> "se espera un número entero";
            case ENUM -> "se espera uno de " + definition.options();
        };
    }
}
