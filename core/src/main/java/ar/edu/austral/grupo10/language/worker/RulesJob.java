package ar.edu.austral.grupo10.language.worker;

import ar.edu.austral.grupo10.language.engine.Rule;
import java.util.List;

/**
 * Pedido de lint o de formato. Sin {@code rules} se usan las del catálogo.
 *
 * @param revision revisión del snippet al pedirlo; vuelve igual en el resultado, para que Snippet
 *     Service descarte los que quedaron viejos
 */
public record RulesJob(
        String snippetId, Long revision, String content, String version, List<Rule> rules)
        implements Job {

    public RulesJob {
        rules = rules == null ? List.of() : rules;
    }

    @Override
    public boolean identified() {
        return snippetId != null && revision != null;
    }
}
