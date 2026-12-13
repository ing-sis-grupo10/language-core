package ar.edu.austral.grupo10.language.dto;

import java.util.List;

/**
 * Pedido de {@code POST /test}. Sin {@code inputs} ni {@code expectedOutputs}, son listas vacías.
 */
public record TestRequest(
        String content, String version, List<String> inputs, List<String> expectedOutputs) {

    public TestRequest {
        inputs = inputs == null ? List.of() : inputs;
        expectedOutputs = expectedOutputs == null ? List.of() : expectedOutputs;
    }
}
