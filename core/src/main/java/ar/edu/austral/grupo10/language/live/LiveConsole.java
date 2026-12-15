package ar.edu.austral.grupo10.language.live;

import ar.edu.austral.grupo10.language.engine.Console;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.Consumer;

/** La consola de alguien conectado: manda cada salida y espera cada input. */
class LiveConsole implements Console {

    private final Consumer<ServerMessage> client;
    private final BlockingQueue<String> answers = new LinkedBlockingQueue<>();

    LiveConsole(Consumer<ServerMessage> client) {
        this.client = client;
    }

    @Override
    public void print(String line) {
        client.accept(ServerMessage.output(line));
    }

    @Override
    public String read(String prompt) {
        client.accept(ServerMessage.input(prompt));
        try {
            return answers.take();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DisconnectedException(e);
        }
    }

    void answer(String value) {
        answers.add(value);
    }
}
