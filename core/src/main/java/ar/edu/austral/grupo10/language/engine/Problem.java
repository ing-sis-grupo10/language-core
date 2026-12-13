package ar.edu.austral.grupo10.language.engine;

/**
 * Un error de sintaxis o una violación de lint.
 *
 * @param rule nombre de la regla de lint que no se cumple; {@code null} en errores de sintaxis
 * @param message descripción legible del problema
 * @param line línea donde empieza el problema, desde 1
 * @param column columna donde empieza el problema, desde 1, contando caracteres
 */
public record Problem(String rule, String message, int line, int column) {

    public Problem {
        if (line < 1 || column < 1) {
            throw new IllegalArgumentException(
                    "Las posiciones empiezan en 1: línea " + line + ", columna " + column);
        }
    }

    public static Problem syntax(String message, int line, int column) {
        return new Problem(null, message, line, column);
    }

    public static Problem lint(String rule, String message, int line, int column) {
        return new Problem(rule, message, line, column);
    }
}
