package ar.edu.austral.grupo10.language.engine;

/**
 * Una regla como viaja en un pedido: {@code { name, enabled, value }}.
 *
 * @param value valor en su tipo JSON: {@code null}, {@link Boolean}, {@link Integer} o {@link
 *     String}
 */
public record Rule(String name, boolean enabled, Object value) {}
