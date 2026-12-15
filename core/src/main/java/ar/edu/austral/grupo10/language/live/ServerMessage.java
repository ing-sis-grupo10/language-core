package ar.edu.austral.grupo10.language.live;

/**
 * Lo que recibe el cliente: una salida ({@code output}), un pedido de input ({@code input}) o el
 * final ({@code end}). Cada tipo usa solo algunos campos; el resto va en {@code null}.
 *
 * @param passed solo al final de un test
 */
record ServerMessage(String type, String text, String error, Boolean passed) {

    static ServerMessage output(String line) {
        return new ServerMessage("output", line, null, null);
    }

    static ServerMessage input(String prompt) {
        return new ServerMessage("input", prompt, null, null);
    }

    static ServerMessage end(String error, Boolean passed) {
        return new ServerMessage("end", null, error, passed);
    }
}
