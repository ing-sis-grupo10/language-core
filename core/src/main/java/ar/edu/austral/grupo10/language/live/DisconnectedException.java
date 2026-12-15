package ar.edu.austral.grupo10.language.live;

/** El cliente se fue, o se acabó el tiempo: no tiene sentido seguir ejecutando. */
class DisconnectedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    DisconnectedException(Throwable cause) {
        super("Se cortó la ejecución en vivo", cause);
    }
}
