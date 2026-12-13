package ar.edu.austral.grupo10.language.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.edu.austral.grupo10.language.engine.LanguageInfo;
import ar.edu.austral.grupo10.language.engine.RuleDefinition;
import java.util.List;
import org.junit.jupiter.api.Test;

class DtoTest {

    @Test
    void missingListsBecomeEmpty() {
        assertTrue(new LintRequest("c", "1", null).rules().isEmpty());
        assertTrue(new FormatRequest("c", "1", null).rules().isEmpty());
        assertTrue(new ExecuteRequest("c", "1", null).inputs().isEmpty());
        TestRequest test = new TestRequest("c", "1", null, null);
        assertTrue(test.inputs().isEmpty());
        assertTrue(test.expectedOutputs().isEmpty());
    }

    @Test
    void infoAddsTheContractVersion() {
        InfoResponse info =
                InfoResponse.from(new LanguageInfo("lang", List.of("1.0"), "1.0", "3.1.0"));
        assertEquals("lang", info.language());
        assertEquals("1", info.contractVersion());
    }

    @Test
    void ruleTypeIsLowercase() {
        RuleDefinitionResponse rule =
                RuleDefinitionResponse.from(
                        RuleDefinition.number("indent", "Indentación", true, 2));
        assertEquals("number", rule.type());
        assertEquals(2, rule.value());
    }

    @Test
    void validResponseIsTrue() {
        assertTrue(ValidResponse.ok().valid());
    }
}
