package ar.edu.austral.grupo10.language.dto;

import ar.edu.austral.grupo10.language.engine.RuleDefinition;
import java.util.List;
import java.util.Locale;

/**
 * Una regla del catálogo como la devuelven {@code GET /rules/lint} y {@code GET /rules/format}. El
 * tipo va en minúsculas ({@code "flag"}, {@code "boolean"}, {@code "number"}, {@code "enum"}) como
 * dice el contrato.
 */
public record RuleDefinitionResponse(
        String name,
        String description,
        String type,
        List<String> options,
        boolean enabled,
        Object value) {

    public static RuleDefinitionResponse from(RuleDefinition rule) {
        return new RuleDefinitionResponse(
                rule.name(),
                rule.description(),
                rule.type().name().toLowerCase(Locale.ROOT),
                rule.options(),
                rule.enabled(),
                rule.value());
    }
}
