package ar.edu.austral.grupo10.language.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.edu.austral.grupo10.language.engine.Rule;
import ar.edu.austral.grupo10.language.engine.RuleDefinition;
import ar.edu.austral.grupo10.language.engine.Rules;
import java.util.List;
import org.junit.jupiter.api.Test;

class RuleResolverTest {

    private static final List<RuleDefinition> CATALOG =
            List.of(
                    RuleDefinition.flag("single_space", "Un espacio", false),
                    RuleDefinition.bool("space_before_colon", "Espacio antes de :", true, false),
                    RuleDefinition.number("indent", "Indentación", true, 2),
                    RuleDefinition.oneOf(
                            "naming",
                            "Nombres",
                            true,
                            List.of("camel_case", "snake_case"),
                            "camel_case"));

    @Test
    void withoutRulesEverythingHasItsDefault() {
        Rules rules = RuleResolver.resolve(CATALOG, List.of());
        assertFalse(rules.isEnabled("single_space"));
        assertFalse(rules.booleanValue("space_before_colon"));
        assertEquals(2, rules.numberValue("indent"));
        assertEquals("camel_case", rules.enumValue("naming"));
    }

    @Test
    void sentRulesReplaceTheDefault() {
        Rules rules =
                RuleResolver.resolve(
                        CATALOG,
                        List.of(
                                new Rule("single_space", true, null),
                                new Rule("naming", true, "snake_case")));
        assertTrue(rules.isEnabled("single_space"));
        assertEquals("snake_case", rules.enumValue("naming"));
        assertEquals(2, rules.numberValue("indent"));
    }

    @Test
    void rejectsValuesOutsideTheCatalog() {
        assertThrows(
                InvalidRulesException.class,
                () -> RuleResolver.resolve(CATALOG, List.of(new Rule("naming", true, "kebab"))));
        assertThrows(
                InvalidRulesException.class,
                () -> RuleResolver.resolve(CATALOG, List.of(new Rule("single_space", true, 1))));
        assertThrows(
                InvalidRulesException.class,
                () ->
                        RuleResolver.resolve(
                                CATALOG, List.of(new Rule("space_before_colon", true, "true"))));
    }
}
