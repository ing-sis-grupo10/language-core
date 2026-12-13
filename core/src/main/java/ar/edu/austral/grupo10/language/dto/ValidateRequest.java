package ar.edu.austral.grupo10.language.dto;

/** Pedido de {@code POST /validate}. */
public record ValidateRequest(String content, String version) {}
