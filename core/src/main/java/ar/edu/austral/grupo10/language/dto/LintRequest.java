package ar.edu.austral.grupo10.language.dto;

import ar.edu.austral.grupo10.language.engine.Rule;
import java.util.List;

/** Pedido de {@code POST /lint}. Sin {@code rules} se usan las del catálogo. */
public record LintRequest(String content, String version, List<Rule> rules) {

    public LintRequest {
        rules = rules == null ? List.of() : rules;
    }
}
