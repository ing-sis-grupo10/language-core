package ar.edu.austral.grupo10.language.engine;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;

/** Responde con inputs que ya se conocen, en orden, y junta las salidas. */
class ReplayConsole implements Console {

    private final Deque<String> inputs;
    private final Consumer<String> onOutput;
    private final List<String> outputs = new ArrayList<>();

    ReplayConsole(List<String> inputs, Consumer<String> onOutput) {
        this.inputs = new ArrayDeque<>(inputs);
        this.onOutput = onOutput;
    }

    @Override
    public void print(String line) {
        outputs.add(line);
        onOutput.accept(line);
    }

    @Override
    public String read(String prompt) {
        if (inputs.isEmpty()) {
            throw new MissingInputException(prompt);
        }
        return inputs.poll();
    }

    List<String> outputs() {
        return outputs;
    }

    /** El programa pidió un input y no quedaba ninguno. */
    static final class MissingInputException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        MissingInputException(String prompt) {
            super("Faltan inputs para: " + prompt);
        }
    }
}
