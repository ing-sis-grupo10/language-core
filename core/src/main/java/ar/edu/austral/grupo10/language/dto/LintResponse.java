package ar.edu.austral.grupo10.language.dto;

import ar.edu.austral.grupo10.language.engine.Problem;
import java.util.List;

/** Respuesta de {@code POST /lint}. */
public record LintResponse(List<Problem> violations) {}
