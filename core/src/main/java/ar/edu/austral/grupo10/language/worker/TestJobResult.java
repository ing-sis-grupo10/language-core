package ar.edu.austral.grupo10.language.worker;

import java.util.List;

/** Lo que se publica en {@code test-results}. Un test que no se pudo correr no pasó. */
public record TestJobResult(
        String language,
        String snippetId,
        String testId,
        long revision,
        boolean passed,
        List<String> outputs,
        String error) {}
