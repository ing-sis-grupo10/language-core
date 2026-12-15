package ar.edu.austral.grupo10.language.engine;

/** Por donde un programa en ejecución muestra sus salidas y pide sus inputs. */
public interface Console {

    /** Una línea que imprimió el programa. Se llama en el momento, no al final. */
    void print(String line);

    /** El programa necesita un input. No vuelve hasta tenerlo. */
    String read(String prompt);
}
