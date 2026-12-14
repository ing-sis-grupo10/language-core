package ar.edu.austral.grupo10.language.worker;

/**
 * Una operación que se puede pedir por la cola. Lee de {@code <operation>-requests.<lenguaje>} y
 * publica en {@code <operation>-results}.
 *
 * <p>Para agregar una operación se agrega un handler: el consumo, los reintentos y el ACK son
 * iguales para todas y los resuelve {@link JobConsumer}.
 *
 * @param <J> el pedido
 */
public interface JobHandler<J extends Job> {

    /** Nombre de la operación en los streams, por ejemplo "lint". */
    String operation();

    Class<J> jobType();

    /** Hace el trabajo y devuelve el resultado a publicar. */
    Object process(J job);

    /** El resultado a publicar cuando el trabajo no se pudo hacer. */
    Object failed(J job, String reason);
}
