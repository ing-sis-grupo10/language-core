package ar.edu.austral.grupo10.language.dto;

import java.util.List;

/** Pedido de {@code POST /execute}. Sin {@code inputs} se ejecuta sin entrada. */
public record ExecuteRequest(String content, String version, List<String> inputs) {

    public ExecuteRequest {
        inputs = inputs == null ? List.of() : inputs;
    }
}
