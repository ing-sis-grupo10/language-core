package ar.edu.austral.grupo10.language.worker;

/**
 * Lo que se publica en {@code language-versions} al arrancar. Si la versión cambió, Snippet Service
 * vuelve a validar los snippets del lenguaje (#17).
 */
public record VersionAnnouncement(String language, String implementationVersion) {}
