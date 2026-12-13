package ar.edu.austral.grupo10.language.web;

/** El pedido está mal armado: falta un campo o la versión no está soportada. Se responde 400. */
public class BadRequestException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public BadRequestException(String message) {
        super(message);
    }
}
