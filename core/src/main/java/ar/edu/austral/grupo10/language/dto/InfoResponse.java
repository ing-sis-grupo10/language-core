package ar.edu.austral.grupo10.language.dto;

import ar.edu.austral.grupo10.language.engine.LanguageInfo;
import java.util.List;

/** Respuesta de {@code GET /info}: los datos del lenguaje más la versión del contrato. */
public record InfoResponse(
        String language,
        List<String> versions,
        String defaultVersion,
        String implementationVersion,
        String contractVersion,
        String extension) {

    /** Versión del contrato de docs/contracts.md que implementa esta librería. */
    public static final String CONTRACT_VERSION = "1";

    public static InfoResponse from(LanguageInfo info) {
        return new InfoResponse(
                info.language(),
                info.versions(),
                info.defaultVersion(),
                info.implementationVersion(),
                CONTRACT_VERSION,
                info.extension());
    }
}
