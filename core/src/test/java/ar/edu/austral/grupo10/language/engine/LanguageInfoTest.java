package ar.edu.austral.grupo10.language.engine;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class LanguageInfoTest {

    @Test
    void supportsOnlyItsVersions() {
        LanguageInfo info = new LanguageInfo("lang", List.of("1.0", "1.1"), "1.1", "3.1.0");
        assertTrue(info.supports("1.0"));
        assertFalse(info.supports("9.9"));
    }

    @Test
    void defaultVersionMustBeSupported() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new LanguageInfo("lang", List.of("1.0"), "1.1", "3.1.0"));
    }

    @Test
    void needsAtLeastOneVersion() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new LanguageInfo("lang", List.of(), "1.0", "3.1.0"));
    }

    @Test
    void extensionIsOptional() {
        assertNull(new LanguageInfo("lang", List.of("1.0"), "1.0", "3.1.0").extension());
    }

    @Test
    void extensionHasNoDot() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new LanguageInfo("lang", List.of("1.0"), "1.0", "3.1.0", ".ps"));
    }
}
