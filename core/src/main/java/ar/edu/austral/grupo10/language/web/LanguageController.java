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
import ar.edu.austral.grupo10.language.engine.TestResult;
import ar.edu.austral.grupo10.language.service.LanguageService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Los endpoints del contrato de los servicios de lenguaje. Solo traduce entre HTTP y {@link
 * LanguageService}; los errores los traduce {@link LanguageExceptionHandler}.
 */
@RestController
public class LanguageController {

    private final LanguageService service;

    public LanguageController(LanguageService service) {
        this.service = service;
    }

    @GetMapping("/info")
    public InfoResponse info() {
        return InfoResponse.from(service.info());
    }

    @GetMapping("/rules/lint")
    public List<RuleDefinitionResponse> lintRules(
            @RequestParam(name = "version", required = false) String version) {
        return service.lintRules(version).stream().map(RuleDefinitionResponse::from).toList();
    }

    @GetMapping("/rules/format")
    public List<RuleDefinitionResponse> formatRules(
            @RequestParam(name = "version", required = false) String version) {
        return service.formatRules(version).stream().map(RuleDefinitionResponse::from).toList();
    }

    @PostMapping("/validate")
    public ValidResponse validate(@RequestBody ValidateRequest request) {
        service.requireValidCode(request.content(), request.version());
        return ValidResponse.ok();
    }

    @PostMapping("/lint")
    public LintResponse lint(@RequestBody LintRequest request) {
        return new LintResponse(
                service.lint(request.content(), request.version(), request.rules()));
    }

    @PostMapping("/format")
    public FormatResponse format(@RequestBody FormatRequest request) {
        return new FormatResponse(
                service.format(request.content(), request.version(), request.rules()));
    }

    @PostMapping("/execute")
    public ExecutionResult execute(@RequestBody ExecuteRequest request) {
        return service.execute(request.content(), request.version(), request.inputs());
    }

    @PostMapping("/test")
    public TestResult test(@RequestBody TestRequest request) {
        return service.test(
                request.content(), request.version(), request.inputs(), request.expectedOutputs());
    }
}
