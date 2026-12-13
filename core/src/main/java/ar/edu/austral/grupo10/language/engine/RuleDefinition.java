package ar.edu.austral.grupo10.language.engine;

import java.util.List;
import java.util.Objects;

/**
 * Una regla del catálogo de un lenguaje, con su valor por defecto. Se crea con los métodos de
 * fábrica ({@link #flag}, {@link #bool}, {@link #number}, {@link #oneOf}), que garantizan que el
 * valor por defecto coincida con el tipo.
 *
 * @param options valores posibles; solo en reglas {@link RuleType#ENUM}, vacía en las demás
 * @param enabled si la regla está activada por defecto
 * @param value valor por defecto: {@code null} (flag), {@link Boolean}, {@link Integer} o un {@link
 *     String} de {@code options}
 */
public record RuleDefinition(
        String name,
        String description,
        RuleType type,
        List<String> options,
        boolean enabled,
        Object value) {

    public RuleDefinition {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(type, "type");
        options = List.copyOf(options);
        if (type == RuleType.ENUM && options.isEmpty()) {
            throw new IllegalArgumentException("La regla " + name + " es enum y no tiene options");
        }
        if (type != RuleType.ENUM && !options.isEmpty()) {
            throw new IllegalArgumentException("Solo las reglas enum tienen options: " + name);
        }
        if (!accepts(type, options, value)) {
            throw new IllegalArgumentException(
                    "El valor por defecto " + value + " no es válido para la regla " + name);
        }
    }

    public static RuleDefinition flag(String name, String description, boolean enabled) {
        return new RuleDefinition(name, description, RuleType.FLAG, List.of(), enabled, null);
    }

    public static RuleDefinition bool(
            String name, String description, boolean enabled, boolean value) {
        return new RuleDefinition(name, description, RuleType.BOOLEAN, List.of(), enabled, value);
    }

    public static RuleDefinition number(
            String name, String description, boolean enabled, int value) {
        return new RuleDefinition(name, description, RuleType.NUMBER, List.of(), enabled, value);
    }

    public static RuleDefinition oneOf(
            String name, String description, boolean enabled, List<String> options, String value) {
        return new RuleDefinition(name, description, RuleType.ENUM, options, enabled, value);
    }

    /** Si {@code value} es un valor válido para esta regla. */
    public boolean accepts(Object value) {
        return accepts(type, options, value);
    }

    private static boolean accepts(RuleType type, List<String> options, Object value) {
        return switch (type) {
            case FLAG -> value == null;
            case BOOLEAN -> value instanceof Boolean;
            case NUMBER -> value instanceof Integer;
            case ENUM -> value instanceof String text && options.contains(text);
        };
    }
}
