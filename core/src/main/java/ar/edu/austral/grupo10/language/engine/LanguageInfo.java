package ar.edu.austral.grupo10.language.engine;

import java.util.List;
import java.util.Objects;

/**
 * Datos del lenguaje que expone {@code GET /info}.
 *
 * @param language nombre del lenguaje, el mismo que usa Snippet Service (por ejemplo "printscript")
 * @param versions versiones del lenguaje que soporta el servicio
 * @param defaultVersion versión que se usa cuando un pedido de catálogo no indica ninguna
 * @param implementationVersion versión del motor del lenguaje; cuando cambia, se re-validan los
 *     snippets (#17)
 */
public record LanguageInfo(
        String language,
        List<String> versions,
        String defaultVersion,
        String implementationVersion) {

    public LanguageInfo {
        Objects.requireNonNull(language, "language");
        Objects.requireNonNull(implementationVersion, "implementationVersion");
        versions = List.copyOf(versions);
        if (versions.isEmpty()) {
            throw new IllegalArgumentException(
                    "El lenguaje tiene que soportar al menos una versión");
        }
        if (!versions.contains(defaultVersion)) {
            throw new IllegalArgumentException(
                    "La versión por defecto " + defaultVersion + " no está en " + versions);
        }
    }

    public boolean supports(String version) {
        return versions.contains(version);
    }
}
