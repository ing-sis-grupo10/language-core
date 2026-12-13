package ar.edu.austral.grupo10.language.rules;

/** Las reglas del pedido no cumplen el catálogo del lenguaje. Se responde {@code 400}. */
public class InvalidRulesException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidRulesException(String message) {
        super(message);
    }
}
