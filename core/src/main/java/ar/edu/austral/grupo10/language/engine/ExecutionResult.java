package ar.edu.austral.grupo10.language.engine;

import java.util.List;

/**
 * Resultado de ejecutar un snippet.
 *
 * @param outputs salidas producidas, en orden (si hubo error, las producidas hasta ese momento)
 * @param error descripción del error de ejecución; {@code null} si terminó bien
 */
public record ExecutionResult(List<String> outputs, String error) {

    public ExecutionResult {
        outputs = List.copyOf(outputs);
    }

    public static ExecutionResult success(List<String> outputs) {
        return new ExecutionResult(outputs, null);
    }

    public static ExecutionResult failure(List<String> outputs, String error) {
        return new ExecutionResult(outputs, error);
    }

    public boolean succeeded() {
        return error == null;
    }
}
