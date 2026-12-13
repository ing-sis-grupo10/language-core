package ar.edu.austral.grupo10.language.tck;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import tools.jackson.databind.json.JsonMapper;

/**
 * Kit de tests de contrato de los servicios de lenguaje (docs/contracts.md). Cada servicio lo
 * hereda y le da ejemplos de su lenguaje:
 *
 * <pre>{@code
 * class PrintScriptContractTest extends LanguageContractTest {
 *     @Override
 *     protected ContractSamples samples() { ... }
 * }
 * }</pre>
 *
 * <p>No prueba que el lenguaje funcione bien (eso lo prueban los tests de su engine): prueba que se
 * comporta igual que cualquier otro lenguaje. Si un servicio pasa el TCK, Snippet Service lo puede
 * usar sin saber nada de él.
 */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class LanguageContractTest {

    private static final Set<String> RULE_TYPES = Set.of("flag", "boolean", "number", "enum");
    private static final String[] CODE_ENDPOINTS = {
        "/validate", "/lint", "/format", "/execute", "/test"
    };

    private final JsonMapper json = JsonMapper.builder().build();

    @Autowired private MockMvc mvc;

    private ContractSamples samples;

    /** Ejemplos de código del lenguaje que se está probando. */
    protected abstract ContractSamples samples();

    @BeforeEach
    void loadSamples() {
        samples = samples();
    }

    // --- /info

    @Test
    void infoDescribesTheLanguage() throws Exception {
        Map<String, Object> info = getJson("/info");
        assertTrue(info.get("language") instanceof String, "language");
        List<?> versions = (List<?>) info.get("versions");
        assertFalse(versions.isEmpty(), "versions no puede estar vacía");
        assertTrue(
                versions.contains(info.get("defaultVersion")), "defaultVersion está en versions");
        assertTrue(
                versions.contains(samples.version()),
                "la versión de los ejemplos está en versions");
        assertTrue(info.get("implementationVersion") instanceof String, "implementationVersion");
        assertEquals("1", info.get("contractVersion"));
    }

    // --- catálogos de reglas

    @Test
    void everyCatalogIsWellFormed() throws Exception {
        for (Object version : (List<?>) getJson("/info").get("versions")) {
            for (String kind : List.of("lint", "format")) {
                List<Map<String, Object>> catalog = catalog(kind, (String) version);
                Set<Object> names = new HashSet<>();
                for (Map<String, Object> rule : catalog) {
                    assertTrue(names.add(rule.get("name")), "regla repetida: " + rule.get("name"));
                    assertWellFormed(rule);
                }
            }
        }
    }

    @Test
    void catalogOfUnsupportedVersionIsBadRequest() throws Exception {
        mvc.perform(get("/rules/lint").param("version", "no-existe"))
                .andExpect(status().isBadRequest())
                .andExpect(hasMessage());
    }

    // --- pedidos mal armados (400)

    @Test
    void missingContentIsBadRequest() throws Exception {
        for (String endpoint : CODE_ENDPOINTS) {
            send(endpoint, body(null, samples.version()))
                    .andExpect(status().isBadRequest())
                    .andExpect(hasMessage());
        }
    }

    @Test
    void missingVersionIsBadRequest() throws Exception {
        for (String endpoint : CODE_ENDPOINTS) {
            send(endpoint, body(samples.validCode(), null))
                    .andExpect(status().isBadRequest())
                    .andExpect(hasMessage());
        }
    }

    @Test
    void unsupportedVersionIsBadRequest() throws Exception {
        for (String endpoint : CODE_ENDPOINTS) {
            send(endpoint, body(samples.validCode(), "no-existe"))
                    .andExpect(status().isBadRequest())
                    .andExpect(hasMessage());
        }
    }

    @Test
    void malformedJsonIsBadRequest() throws Exception {
        for (String endpoint : CODE_ENDPOINTS) {
            mvc.perform(
                            post(endpoint)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"content\":"))
                    .andExpect(status().isBadRequest())
                    .andExpect(hasMessage());
        }
    }

    // --- validación y código inválido (422)

    @Test
    void validCodeIsValid() throws Exception {
        send("/validate", body(samples.validCode(), samples.version()))
                .andExpect(status().isOk())
                .andExpect(result -> assertEquals(true, read(result, "$.valid")));
    }

    @Test
    void validateDoesNotExecuteTheCode() throws Exception {
        // El código lee inputs y no se le pasa ninguno: si /validate lo ejecutara, fallaría.
        send("/validate", body(samples.execution().code(), samples.version()))
                .andExpect(status().isOk());
    }

    @Test
    void invalidCodeReturnsProblemsFromOne() throws Exception {
        send("/validate", body(samples.invalidCode(), samples.version()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(
                        result -> {
                            List<Map<String, Object>> errors = read(result, "$.errors");
                            assertFalse(errors.isEmpty(), "un 422 tiene al menos un error");
                            errors.forEach(error -> assertProblem(error, Set.of()));
                            errors.forEach(
                                    error ->
                                            assertNull(
                                                    error.get("rule"),
                                                    "los errores de sintaxis no tienen regla"));
                        });
    }

    @Test
    void everyOperationRejectsInvalidCode() throws Exception {
        for (String endpoint : List.of("/lint", "/format", "/execute", "/test")) {
            send(endpoint, body(samples.invalidCode(), samples.version()))
                    .andExpect(status().isUnprocessableContent());
        }
    }

    // --- reglas

    @Test
    void sendingTheDefaultsIsTheSameAsSendingNothing() throws Exception {
        for (String kind : List.of("lint", "format")) {
            List<Map<String, Object>> defaults = new ArrayList<>();
            for (Map<String, Object> rule : catalog(kind, samples.version())) {
                defaults.add(rule(rule.get("name"), rule.get("enabled"), rule.get("value")));
            }
            String withoutRules = sendOk("/" + kind, body(samples.validCode(), samples.version()));
            String withDefaults = sendOk("/" + kind, withRules(samples.validCode(), defaults));
            assertEquals(json.readTree(withoutRules), json.readTree(withDefaults), kind);
        }
    }

    @Test
    void lintViolationsNameARuleOfTheCatalog() throws Exception {
        Set<Object> names = new HashSet<>();
        catalog("lint", samples.version()).forEach(rule -> names.add(rule.get("name")));
        List<Map<String, Object>> violations =
                JsonPath.read(
                        sendOk("/lint", body(samples.validCode(), samples.version())),
                        "$.violations");
        violations.forEach(violation -> assertProblem(violation, names));
    }

    @Test
    void unknownRuleIsBadRequest() throws Exception {
        for (String kind : List.of("lint", "format")) {
            List<Map<String, Object>> rules = List.of(rule("regla_que_no_existe", true, null));
            send("/" + kind, withRules(samples.validCode(), rules))
                    .andExpect(status().isBadRequest())
                    .andExpect(hasMessage());
        }
    }

    @Test
    void repeatedRuleIsBadRequest() throws Exception {
        for (String kind : List.of("lint", "format")) {
            List<Map<String, Object>> catalog = catalog(kind, samples.version());
            assumeTrue(!catalog.isEmpty(), "el catálogo de " + kind + " está vacío");
            Map<String, Object> first = catalog.get(0);
            Map<String, Object> rule =
                    rule(first.get("name"), first.get("enabled"), first.get("value"));
            send("/" + kind, withRules(samples.validCode(), List.of(rule, rule)))
                    .andExpect(status().isBadRequest())
                    .andExpect(hasMessage());
        }
    }

    @Test
    void valueOfTheWrongTypeIsBadRequest() throws Exception {
        for (String kind : List.of("lint", "format")) {
            for (Map<String, Object> rule : catalog(kind, samples.version())) {
                Map<String, Object> wrong = rule(rule.get("name"), true, wrongValueFor(rule));
                send("/" + kind, withRules(samples.validCode(), List.of(wrong)))
                        .andExpect(status().isBadRequest())
                        .andExpect(hasMessage());
            }
        }
    }

    // --- ejecución y tests

    @Test
    void executeDeliversInputsInOrder() throws Exception {
        ContractSamples.Execution execution = samples.execution();
        String response = sendOk("/execute", execution(execution.code(), execution.inputs(), null));
        assertEquals(execution.expectedOutputs(), JsonPath.read(response, "$.outputs"));
        assertNull(JsonPath.read(response, "$.error"));
    }

    @Test
    void runtimeErrorIsNotAnHttpError() throws Exception {
        String response = sendOk("/execute", body(samples.runtimeErrorCode(), samples.version()));
        assertNotNull(JsonPath.read(response, "$.error"), "un error de ejecución viene en error");
        assertTrue(JsonPath.<List<?>>read(response, "$.outputs") != null, "outputs siempre viene");
    }

    @Test
    void testPassesWithTheExpectedOutputs() throws Exception {
        ContractSamples.Execution execution = samples.execution();
        String response =
                sendOk(
                        "/test",
                        execution(
                                execution.code(), execution.inputs(), execution.expectedOutputs()));
        assertEquals(true, JsonPath.read(response, "$.passed"));
    }

    @Test
    void testFailsWithOtherOutputs() throws Exception {
        ContractSamples.Execution execution = samples.execution();
        List<String> other = new ArrayList<>(execution.expectedOutputs());
        other.add("una salida que no se produce");
        String response = sendOk("/test", execution(execution.code(), execution.inputs(), other));
        assertEquals(false, JsonPath.read(response, "$.passed"));
        assertEquals(execution.expectedOutputs(), JsonPath.read(response, "$.outputs"));
    }

    @Test
    void testFailsOnRuntimeError() throws Exception {
        String response = sendOk("/test", body(samples.runtimeErrorCode(), samples.version()));
        assertEquals(false, JsonPath.read(response, "$.passed"));
        assertNotNull(JsonPath.read(response, "$.error"));
    }

    @Test
    void executionThatNeverEndsIsCut() throws Exception {
        assumeTrue(samples.neverEndingCode() != null, "el lenguaje no tiene código que no termine");
        String response = sendOk("/execute", body(samples.neverEndingCode(), samples.version()));
        assertNotNull(JsonPath.read(response, "$.error"));
    }

    // --- ayudas

    private static void assertWellFormed(Map<String, Object> rule) {
        Object name = rule.get("name");
        assertTrue(name instanceof String, "name: " + rule);
        assertTrue(rule.get("description") instanceof String, "description de " + name);
        assertTrue(rule.get("enabled") instanceof Boolean, "enabled de " + name);
        String type = (String) rule.get("type");
        assertTrue(RULE_TYPES.contains(type), "type de " + name + ": " + type);
        List<?> options = (List<?>) rule.get("options");
        Object value = rule.get("value");
        switch (type) {
            case "flag" -> assertNull(value, "una flag no tiene valor: " + name);
            case "boolean" -> assertTrue(value instanceof Boolean, "valor boolean de " + name);
            case "number" -> assertTrue(value instanceof Integer, "valor number de " + name);
            default -> assertTrue(options.contains(value), "valor enum de " + name + " en options");
        }
        assertEquals(
                "enum".equals(type), !options.isEmpty(), "solo las enum tienen options: " + name);
    }

    private static void assertProblem(Map<String, Object> problem, Set<Object> rules) {
        assertTrue(problem.get("message") instanceof String, "message: " + problem);
        assertTrue((Integer) problem.get("line") >= 1, "line desde 1: " + problem);
        assertTrue((Integer) problem.get("column") >= 1, "column desde 1: " + problem);
        if (!rules.isEmpty()) {
            assertTrue(rules.contains(problem.get("rule")), "rule del catálogo: " + problem);
        }
    }

    private static Object wrongValueFor(Map<String, Object> rule) {
        return switch ((String) rule.get("type")) {
            case "flag" -> 1;
            case "boolean", "number" -> "valor-de-otro-tipo";
            default -> "opcion-que-no-existe";
        };
    }

    private static ResultMatcher hasMessage() {
        return result -> assertTrue(read(result, "$.message") instanceof String, "{ message }");
    }

    private static <T> T read(MvcResult result, String path) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(StandardCharsets.UTF_8), path);
    }

    private Map<String, Object> getJson(String path) throws Exception {
        return JsonPath.read(
                mvc.perform(get(path))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8),
                "$");
    }

    private List<Map<String, Object>> catalog(String kind, String version) throws Exception {
        return JsonPath.read(
                mvc.perform(get("/rules/" + kind).param("version", version))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8),
                "$");
    }

    private ResultActions send(String path, Map<String, Object> body) throws Exception {
        return mvc.perform(
                post(path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)));
    }

    private String sendOk(String path, Map<String, Object> body) throws Exception {
        return send(path, body)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }

    private static Map<String, Object> body(String content, String version) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("content", content);
        body.put("version", version);
        return body;
    }

    private Map<String, Object> withRules(String content, List<Map<String, Object>> rules) {
        Map<String, Object> body = body(content, samples.version());
        body.put("rules", rules);
        return body;
    }

    private Map<String, Object> execution(String code, List<String> inputs, List<String> expected) {
        Map<String, Object> body = body(code, samples.version());
        body.put("inputs", inputs);
        if (expected != null) {
            body.put("expectedOutputs", expected);
        }
        return body;
    }

    private static Map<String, Object> rule(Object name, Object enabled, Object value) {
        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("name", name);
        rule.put("enabled", enabled);
        rule.put("value", value);
        return rule;
    }
}
