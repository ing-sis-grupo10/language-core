package ar.edu.austral.grupo10.language.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ar.edu.austral.grupo10.language.testapp.TestApplication;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// src/test/resources/cases/http/<caso>/ con input.json (el pedido) y expected.json (status y, si
// importa, el body). Para agregar un caso alcanza con crear la carpeta.
// Del body solo se comparan los campos que están en expected.json.
@SpringBootTest(
        classes = TestApplication.class,
        properties = {"language.execution-timeout=300ms", "language.worker.enabled=false"})
@AutoConfigureMockMvc
class LanguageControllerCasesTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired private MockMvc mvc;

    static Stream<Arguments> cases() throws IOException, URISyntaxException {
        Path root = Path.of(LanguageControllerCasesTest.class.getResource("/cases/http").toURI());
        try (Stream<Path> folders = Files.list(root)) {
            List<Arguments> cases =
                    folders.sorted()
                            .map(folder -> Arguments.of(folder.toFile().getName(), folder))
                            .toList();
            return cases.stream();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void respondsAsExpected(String name, Path folder) throws Exception {
        JsonNode input = JSON.readTree(folder.resolve("input.json").toFile());
        JsonNode expected = JSON.readTree(folder.resolve("expected.json").toFile());

        var call =
                request(
                        HttpMethod.valueOf(input.get("method").asString()),
                        input.get("path").asString());
        // "rawBody" permite mandar un JSON mal formado.
        if (input.has("rawBody")) {
            call.contentType(MediaType.APPLICATION_JSON).content(input.get("rawBody").asString());
        } else if (input.has("body")) {
            call.contentType(MediaType.APPLICATION_JSON).content(input.get("body").toString());
        }

        String body =
                mvc.perform(call)
                        .andExpect(status().is(expected.get("status").asInt()))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);
        if (expected.has("body")) {
            JSONAssert.assertEquals(
                    expected.get("body").toString(), body, JSONCompareMode.STRICT_ORDER);
        }
    }
}
