package ar.edu.austral.grupo10.language.dto;

/** Respuesta {@code 400} o {@code 500}: el pedido está mal armado o falló el servicio. */
public record MessageResponse(String message) {}
