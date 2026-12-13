package ar.edu.austral.grupo10.language.web;

import ar.edu.austral.grupo10.language.dto.ExecuteRequest;
import ar.edu.austral.grupo10.language.dto.FormatRequest;
import ar.edu.austral.grupo10.language.dto.FormatResponse;
import ar.edu.austral.grupo10.language.dto.InfoResponse;
import ar.edu.austral.grupo10.language.dto.LintRequest;
import ar.edu.austral.grupo10.language.dto.LintResponse;
import ar.edu.austral.grupo10.language.dto.RuleDefinitionResponse;
import ar.edu.austral.grupo10.language.dto.TestRequest;
import ar.edu.austral.grupo10.language.dto.ValidResponse;
import ar.edu.austral.grupo10.language.dto.ValidateRequest;
import ar.edu.austral.grupo10.language.engine.ExecutionResult;
import ar.edu.austral.grupo10.language.engine.LanguageEngine;
import ar.edu.austral.grupo10.language.engine.LanguageInfo;
import ar.edu.austral.grupo10.language.engine.Problem;
import ar.edu.austral.grupo10.language.engine.RuleDefinition;
import ar.edu.austral.grupo10.language.engine.Rules;
import ar.edu.austral.grupo10.language.engine.TestResult;
import ar.edu.austral.grupo10.language.rules.RuleResolver;
import java.util.List;
import java.util.function.Function;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Los endpoints del contrato de los servicios de lenguaje. Valida cada pedido antes de llamar al
 * engine, en este orden: campos y versión (400), reglas (400), código (422).
 */
@RestController
public class LanguageController {

    static final String TIMEOUT_MESSAGE = "Tiempo de ejecución excedido";

    private final LanguageEngine engine;
    private final ExecutionLimiter limiter;

    public LanguageController(LanguageEngine engine, ExecutionLimiter limiter) {
        this.engine = engine;
        this.limiter = limiter;
    }

    @GetMapping("/info")
    public InfoResponse info() {
        return InfoResponse.from(engine.info());
    }

    @GetMapping("/rules/lint")
    public List<RuleDefinitionResponse> lintRules(
            @RequestParam(name = "version", required = false) String version) {
        return catalog(version, engine::lintRules);
    }

    @GetMapping("/rules/format")
    public List<RuleDefinitionResponse> formatRules(
            @RequestParam(name = "version", required = false) String version) {
        return catalog(version, engine::formatRules);
    }

    @PostMapping("/validate")
    public ValidResponse validate(@RequestBody ValidateRequest request) {
        requireValidCode(request.content(), request.version());
        return ValidResponse.ok();
    }

    @PostMapping("/lint")
    public LintResponse lint(@RequestBody LintRequest request) {
        requireFields(request.content(), request.version());
        Rules rules = RuleResolver.resolve(engine.lintRules(request.version()), request.rules());
        requireValidCode(request.content(), request.version());
        return new LintResponse(engine.lint(request.content(), request.version(), rules));
    }

    @PostMapping("/format")
    public FormatResponse format(@RequestBody FormatRequest request) {
        requireFields(request.content(), request.version());
        Rules rules = RuleResolver.resolve(engine.formatRules(request.version()), request.rules());
        requireValidCode(request.content(), request.version());
        return new FormatResponse(engine.format(request.content(), request.version(), rules));
    }

    @PostMapping("/execute")
    public ExecutionResult execute(@RequestBody ExecuteRequest request) {
        requireValidCode(request.content(), request.version());
        return limiter.run(
                () -> engine.execute(request.content(), request.version(), request.inputs()),
                () -> ExecutionResult.failure(List.of(), TIMEOUT_MESSAGE));
    }

    @PostMapping("/test")
    public TestResult test(@RequestBody TestRequest request) {
        requireValidCode(request.content(), request.version());
        return limiter.run(
                () ->
                        engine.test(
                                request.content(),
                                request.version(),
                                request.inputs(),
                                request.expectedOutputs()),
                () -> new TestResult(false, List.of(), TIMEOUT_MESSAGE));
    }

    private List<RuleDefinitionResponse> catalog(
            String version, Function<String, List<RuleDefinition>> rules) {
        String resolved = version == null ? engine.info().defaultVersion() : version;
        requireSupported(resolved);
        return rules.apply(resolved).stream().map(RuleDefinitionResponse::from).toList();
    }

    private void requireFields(String content, String version) {
        if (content == null) {
            throw new BadRequestException("Falta content");
        }
        if (version == null) {
            throw new BadRequestException("Falta version");
        }
        requireSupported(version);
    }

    private void requireSupported(String version) {
        LanguageInfo info = engine.info();
        if (!info.supports(version)) {
            throw new BadRequestException(
                    "La versión " + version + " no está soportada. Versiones: " + info.versions());
        }
    }

    private void requireValidCode(String content, String version) {
        requireFields(content, version);
        List<Problem> errors = engine.validate(content, version);
        if (!errors.isEmpty()) {
            throw new InvalidCodeException(errors);
        }
    }
}
