package ar.edu.austral.grupo10.language.engine;

import java.util.List;

/**
 * Resultado de correr un test.
 *
 * @param passed si el test pasó
 * @param outputs salidas producidas, en orden
 * @param error descripción del error de ejecución; {@code null} si terminó bien
 */
public record TestResult(boolean passed, List<String> outputs, String error) {

    public TestResult {
        outputs = List.copyOf(outputs);
    }
}
