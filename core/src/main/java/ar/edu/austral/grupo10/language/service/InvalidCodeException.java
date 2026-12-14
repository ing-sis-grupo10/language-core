package ar.edu.austral.grupo10.language.service;

import ar.edu.austral.grupo10.language.engine.Problem;
import java.util.List;

/** El código del pedido no es válido según el parser del lenguaje. Se responde {@code 422}. */
public class InvalidCodeException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient List<Problem> errors;

    public InvalidCodeException(List<Problem> errors) {
        super("El código es inválido");
        this.errors = List.copyOf(errors);
    }

    public List<Problem> errors() {
        return errors;
    }
}
