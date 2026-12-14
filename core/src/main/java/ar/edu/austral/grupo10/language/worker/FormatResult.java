package ar.edu.austral.grupo10.language.worker;

/**
 * Lo que se publica en {@code format-results}.
 *
 * @param content código formateado; {@code null} si falló
 * @param error por qué falló; {@code null} si salió bien
 */
public record FormatResult(
        String language,
        String snippetId,
        long revision,
        Status status,
        String content,
        String error) {

    public enum Status {
        DONE,
        FAILED
    }
}
