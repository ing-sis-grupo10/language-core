package ar.edu.austral.grupo10.language.tck;

import java.util.List;
import java.util.Objects;

/**
 * Ejemplos de código del lenguaje que necesita el TCK. El TCK no conoce ningún lenguaje: cada
 * servicio le dice qué código es válido, cuál es inválido y cómo se ejecuta.
 *
 * @param version versión del lenguaje en la que valen todos los ejemplos
 * @param validCode código válido
 * @param invalidCode código con un error de sintaxis
 * @param runtimeErrorCode código válido que falla al ejecutarse
 * @param execution código válido que lee inputs, con las salidas que tiene que producir
 * @param neverEndingCode código válido que no termina nunca; {@code null} si el lenguaje no puede
 *     escribirlo (por ejemplo, porque no tiene ciclos): el test del límite de tiempo se saltea
 */
public record ContractSamples(
        String version,
        String validCode,
        String invalidCode,
        String runtimeErrorCode,
        Execution execution,
        String neverEndingCode) {

    public ContractSamples {
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(validCode, "validCode");
        Objects.requireNonNull(invalidCode, "invalidCode");
        Objects.requireNonNull(runtimeErrorCode, "runtimeErrorCode");
        Objects.requireNonNull(execution, "execution");
    }

    /**
     * Un código que lee inputs y las salidas que produce con ellos.
     *
     * @param code código válido que lee al menos un input
     * @param inputs inputs que se le entregan, en orden
     * @param expectedOutputs salidas que tiene que producir con esos inputs
     */
    public record Execution(String code, List<String> inputs, List<String> expectedOutputs) {

        public Execution {
            Objects.requireNonNull(code, "code");
            inputs = List.copyOf(inputs);
            expectedOutputs = List.copyOf(expectedOutputs);
        }
    }
}
