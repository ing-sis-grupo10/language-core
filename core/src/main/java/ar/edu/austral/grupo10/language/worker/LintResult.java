package ar.edu.austral.grupo10.language.worker;

import ar.edu.austral.grupo10.language.engine.Problem;
import java.util.List;

/**
 * Lo que se publica en {@code lint-results}.
 *
 * @param violations reglas que no se cumplen, o errores de sintaxis (sin {@code rule}) si la
 *     versión actual del lenguaje ya no acepta el código
 * @param error por qué falló; {@code null} salvo en {@code FAILED}
 */
public record LintResult(
        String language,
        String snippetId,
        long revision,
        Status status,
        List<Problem> violations,
        String error) {

    public enum Status {
        VALID,
        INVALID,
        FAILED
    }
}
