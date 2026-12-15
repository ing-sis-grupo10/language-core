package ar.edu.austral.grupo10.language.live;

import java.util.List;

/**
 * Lo que manda el cliente.
 *
 * <p>El primero es {@code start}, con el código. Si trae {@code expectedOutputs} es un test: los
 * inputs son los del test y al final se informa si pasó. Si no, los inputs se piden en el momento y
 * cada uno llega en un {@code input}.
 */
record ClientMessage(
        String type,
        String content,
        String version,
        List<String> inputs,
        List<String> expectedOutputs,
        String value) {

    static final String START = "start";
    static final String INPUT = "input";

    ClientMessage {
        inputs = inputs == null ? List.of() : inputs;
    }

    boolean isTest() {
        return expectedOutputs != null;
    }
}
