package ar.edu.austral.grupo10.language.dto;

/** Respuesta de {@code POST /validate} cuando el código es válido. */
public record ValidResponse(boolean valid) {

    public static ValidResponse ok() {
        return new ValidResponse(true);
    }
}
