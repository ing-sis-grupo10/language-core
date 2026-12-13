package ar.edu.austral.grupo10.language.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class RulesTest {

    private final Rules rules =
            Rules.of(
                    List.of(
                            new Rule("single_space", false, null),
                            new Rule("space_before_colon", true, true),
                            new Rule("indent", true, 4),
                            new Rule("identifier_format", true, "snake_case")));

    @Test
    void readsEachValueWithItsType() {
        assertFalse(rules.isEnabled("single_space"));
        assertTrue(rules.isEnabled("indent"));
        assertTrue(rules.booleanValue("space_before_colon"));
        assertEquals(4, rules.numberValue("indent"));
        assertEquals("snake_case", rules.enumValue("identifier_format"));
    }

    @Test
    void unknownRuleIsAnError() {
        assertThrows(IllegalArgumentException.class, () -> rules.isEnabled("missing"));
    }
}
