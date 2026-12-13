package ar.edu.austral.grupo10.language.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ProblemTest {

    @Test
    void syntaxErrorsHaveNoRule() {
        assertNull(Problem.syntax("Se esperaba ';'", 1, 5).rule());
    }

    @Test
    void lintViolationsHaveTheirRule() {
        assertEquals("identifier_format", Problem.lint("identifier_format", "m", 1, 1).rule());
    }

    @Test
    void positionsStartAtOne() {
        assertThrows(IllegalArgumentException.class, () -> Problem.syntax("m", 0, 1));
        assertThrows(IllegalArgumentException.class, () -> Problem.syntax("m", 1, 0));
    }
}
