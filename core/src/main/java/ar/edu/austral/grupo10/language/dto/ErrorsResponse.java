package ar.edu.austral.grupo10.language.dto;

import ar.edu.austral.grupo10.language.engine.Problem;
import java.util.List;

/** Respuesta {@code 422}: el código es inválido. */
public record ErrorsResponse(List<Problem> errors) {}
