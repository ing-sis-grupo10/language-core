package ar.edu.austral.grupo10.language.dto;

import ar.edu.austral.grupo10.language.engine.Rule;
import java.util.List;

/** Pedido de {@code POST /format}. Sin {@code rules} se usan las del catálogo. */
public record FormatRequest(String content, String version, List<Rule> rules) {

    public FormatRequest {
        rules = rules == null ? List.of() : rules;
    }
}
