package ar.edu.austral.grupo10.language.worker;

import java.util.List;

/**
 * Pedido de correr un test de un snippet.
 *
 * @param revision igual que en {@link RulesJob}
 */
public record TestJob(
        String snippetId,
        String testId,
        Long revision,
        String content,
        String version,
        List<String> inputs,
        List<String> expectedOutputs)
        implements Job {

    public TestJob {
        inputs = inputs == null ? List.of() : inputs;
        expectedOutputs = expectedOutputs == null ? List.of() : expectedOutputs;
    }

    @Override
    public boolean identified() {
        return snippetId != null && testId != null && revision != null;
    }
}
