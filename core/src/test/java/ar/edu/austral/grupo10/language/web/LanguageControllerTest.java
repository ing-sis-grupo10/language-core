package ar.edu.austral.grupo10.language.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ar.edu.austral.grupo10.language.testapp.TestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(classes = TestApplication.class, properties = "language.execution-timeout=300ms")
@AutoConfigureMockMvc
class LanguageControllerTest {

    @Autowired private MockMvc mvc;

    private ResultActions send(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    // --- /info y catálogos

    @Test
    void infoIncludesTheContractVersion() throws Exception {
        mvc.perform(get("/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.language").value("fake"))
                .andExpect(jsonPath("$.versions.length()").value(2))
                .andExpect(jsonPath("$.defaultVersion").value("1.1"))
                .andExpect(jsonPath("$.implementationVersion").value("0.1.0"))
                .andExpect(jsonPath("$.contractVersion").value("1"));
    }

    @Test
    void catalogUsesTheDefaultVersion() throws Exception {
        mvc.perform(get("/rules/lint"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[2].type").value("enum"))
                .andExpect(jsonPath("$[2].options[1]").value("snake_case"));
    }

    @Test
    void catalogDependsOnTheVersion() throws Exception {
        mvc.perform(get("/rules/lint").param("version", "1.0"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].value").value(80));
        mvc.perform(get("/rules/format").param("version", "1.0"))
                .andExpect(jsonPath("$[0].name").value("indent"));
    }

    @Test
    void catalogOfUnsupportedVersionIsBadRequest() throws Exception {
        mvc.perform(get("/rules/format").param("version", "9.9"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isString());
    }

    // --- pedido mal armado (400)

    @Test
    void missingContentIsBadRequest() throws Exception {
        send("/validate", "{\"version\":\"1.1\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Falta content"));
    }

    @Test
    void missingVersionIsBadRequest() throws Exception {
        send("/execute", "{\"content\":\"x\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Falta version"));
    }

    @Test
    void unsupportedVersionIsBadRequest() throws Exception {
        send("/validate", "{\"content\":\"x\",\"version\":\"9.9\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void malformedJsonIsBadRequest() throws Exception {
        send("/validate", "{\"content\":").andExpect(status().isBadRequest());
    }

    // --- código inválido (422)

    @Test
    void validCodeIsValid() throws Exception {
        send("/validate", "{\"content\":\"x\",\"version\":\"1.1\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true));
    }

    @Test
    void invalidCodeReturnsProblemsFromOne() throws Exception {
        send("/validate", "{\"content\":\"ab!\",\"version\":\"1.1\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].rule").isEmpty())
                .andExpect(jsonPath("$.errors[0].line").value(1))
                .andExpect(jsonPath("$.errors[0].column").value(3));
    }

    @Test
    void everyOperationRejectsInvalidCode() throws Exception {
        String invalid = "{\"content\":\"!\",\"version\":\"1.1\"}";
        for (String path : new String[] {"/lint", "/format", "/execute", "/test"}) {
            send(path, invalid).andExpect(status().isUnprocessableContent());
        }
    }

    // --- reglas

    @Test
    void lintUsesTheCatalogWhenNoRulesAreSent() throws Exception {
        send("/lint", "{\"content\":\"print\",\"version\":\"1.1\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.violations.length()").value(1))
                .andExpect(jsonPath("$.violations[0].rule").value("no_print"));
    }

    @Test
    void rulesNotSentKeepTheirDefault() throws Exception {
        String rules = "[{\"name\":\"max_length\",\"enabled\":true,\"value\":3}]";
        send("/lint", "{\"content\":\"print\",\"version\":\"1.1\",\"rules\":" + rules + "}")
                .andExpect(jsonPath("$.violations.length()").value(2));
    }

    @Test
    void disabledRuleIsNotApplied() throws Exception {
        String rules = "[{\"name\":\"no_print\",\"enabled\":false,\"value\":null}]";
        send("/lint", "{\"content\":\"print\",\"version\":\"1.1\",\"rules\":" + rules + "}")
                .andExpect(jsonPath("$.violations.length()").value(0));
    }

    @Test
    void nullValueUsesTheDefault() throws Exception {
        String rules = "[{\"name\":\"indent\",\"enabled\":true,\"value\":null}]";
        send("/format", "{\"content\":\" x \",\"version\":\"1.1\",\"rules\":" + rules + "}")
                .andExpect(jsonPath("$.content").value("  x"));
    }

    @Test
    void formatAppliesTheRules() throws Exception {
        String rules =
                "[{\"name\":\"indent\",\"enabled\":true,\"value\":4},"
                        + "{\"name\":\"trim\",\"enabled\":true,\"value\":false}]";
        send("/format", "{\"content\":\"x \",\"version\":\"1.1\",\"rules\":" + rules + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("    x "));
    }

    @Test
    void unknownRuleIsBadRequest() throws Exception {
        String rules = "[{\"name\":\"nope\",\"enabled\":true,\"value\":null}]";
        send("/lint", "{\"content\":\"x\",\"version\":\"1.1\",\"rules\":" + rules + "}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("La regla nope no existe"));
    }

    @Test
    void repeatedRuleIsBadRequest() throws Exception {
        String rule = "{\"name\":\"no_print\",\"enabled\":true,\"value\":null}";
        send(
                        "/lint",
                        "{\"content\":\"x\",\"version\":\"1.1\",\"rules\":["
                                + rule
                                + ","
                                + rule
                                + "]}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void valueOfTheWrongTypeIsBadRequest() throws Exception {
        String rules = "[{\"name\":\"indent\",\"enabled\":true,\"value\":\"4\"}]";
        send("/format", "{\"content\":\"x\",\"version\":\"1.1\",\"rules\":" + rules + "}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void rulesAreCheckedBeforeTheCode() throws Exception {
        String rules = "[{\"name\":\"nope\",\"enabled\":true,\"value\":null}]";
        send("/lint", "{\"content\":\"!\",\"version\":\"1.1\",\"rules\":" + rules + "}")
                .andExpect(status().isBadRequest());
    }

    // --- ejecución y tests

    @Test
    void executeReturnsOutputs() throws Exception {
        send("/execute", "{\"content\":\"x\",\"version\":\"1.1\",\"inputs\":[\"a\"]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outputs[0]").value("out:x"))
                .andExpect(jsonPath("$.outputs[1]").value("a"))
                .andExpect(jsonPath("$.error").isEmpty());
    }

    @Test
    void runtimeErrorIsNotAnHttpError() throws Exception {
        send("/execute", "{\"content\":\"fail\",\"version\":\"1.1\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outputs[0]").value("antes"))
                .andExpect(jsonPath("$.error").value("Falló la ejecución"));
    }

    @Test
    void executionThatTakesTooLongIsCut() throws Exception {
        send("/execute", "{\"content\":\"sleep\",\"version\":\"1.1\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.error").value(LanguageController.TIMEOUT_MESSAGE));
        send("/test", "{\"content\":\"sleep\",\"version\":\"1.1\"}")
                .andExpect(jsonPath("$.passed").value(false))
                .andExpect(jsonPath("$.error").value(LanguageController.TIMEOUT_MESSAGE));
    }

    @Test
    void testPassesWhenOutputsMatch() throws Exception {
        send(
                        "/test",
                        "{\"content\":\"x\",\"version\":\"1.1\",\"inputs\":[\"a\"],"
                                + "\"expectedOutputs\":[\"out:x\",\"a\"]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passed").value(true));
    }

    @Test
    void testFailsWhenOutputsDiffer() throws Exception {
        send("/test", "{\"content\":\"x\",\"version\":\"1.1\",\"expectedOutputs\":[\"otro\"]}")
                .andExpect(jsonPath("$.passed").value(false))
                .andExpect(jsonPath("$.outputs[0]").value("out:x"));
    }

    @Test
    void engineFailureIsInternalError() throws Exception {
        send("/execute", "{\"content\":\"crash\",\"version\":\"1.1\"}")
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Error interno del servicio"));
    }
}
