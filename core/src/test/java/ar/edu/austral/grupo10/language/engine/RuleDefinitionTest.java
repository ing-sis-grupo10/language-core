package ar.edu.austral.grupo10.language.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class RuleDefinitionTest {

    private static final List<String> CASES = List.of("camel_case", "snake_case");

    @Test
    void factoriesBuildEachType() {
        assertEquals(RuleType.FLAG, RuleDefinition.flag("a", "A", true).type());
        assertEquals(RuleType.BOOLEAN, RuleDefinition.bool("b", "B", true, false).type());
        assertEquals(RuleType.NUMBER, RuleDefinition.number("c", "C", true, 2).type());
        assertEquals(
                RuleType.ENUM, RuleDefinition.oneOf("d", "D", true, CASES, "camel_case").type());
    }

    @Test
    void acceptsOnlyValuesOfItsType() {
        assertTrue(RuleDefinition.flag("a", "A", true).accepts(null));
        assertFalse(RuleDefinition.flag("a", "A", true).accepts(true));
        assertTrue(RuleDefinition.bool("b", "B", true, false).accepts(true));
        assertFalse(RuleDefinition.bool("b", "B", true, false).accepts("true"));
        assertTrue(RuleDefinition.number("c", "C", true, 2).accepts(4));
        assertFalse(RuleDefinition.number("c", "C", true, 2).accepts("4"));
        RuleDefinition identifiers = RuleDefinition.oneOf("d", "D", true, CASES, "camel_case");
        assertTrue(identifiers.accepts("snake_case"));
        assertFalse(identifiers.accepts("kebab_case"));
        assertFalse(identifiers.accepts(null));
    }

    @Test
    void rejectsDefaultValueThatDoesNotMatchTheType() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new RuleDefinition("c", "C", RuleType.NUMBER, List.of(), true, "2"));
        assertThrows(
                IllegalArgumentException.class,
                () -> RuleDefinition.oneOf("d", "D", true, CASES, "kebab_case"));
    }

    @Test
    void onlyEnumRulesHaveOptions() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new RuleDefinition("d", "D", RuleType.ENUM, List.of(), true, "x"));
        assertThrows(
                IllegalArgumentException.class,
                () -> new RuleDefinition("b", "B", RuleType.BOOLEAN, CASES, true, true));
    }
}
