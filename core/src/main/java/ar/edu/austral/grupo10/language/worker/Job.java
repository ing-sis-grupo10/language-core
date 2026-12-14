package ar.edu.austral.grupo10.language.worker;

/** Un pedido que llegó por la cola. */
public interface Job {

    /**
     * Si trae los datos con los que Snippet Service reconoce el resultado. Sin ellos no hay a quién
     * avisarle, así que el pedido se descarta.
     */
    boolean identified();
}
