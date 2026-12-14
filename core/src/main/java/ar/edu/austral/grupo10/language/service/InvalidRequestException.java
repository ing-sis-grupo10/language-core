package ar.edu.austral.grupo10.language.service;

/** El pedido está mal armado: falta un campo o la versión no está soportada. Se responde 400. */
public class InvalidRequestException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidRequestException(String message) {
        super(message);
    }
}
