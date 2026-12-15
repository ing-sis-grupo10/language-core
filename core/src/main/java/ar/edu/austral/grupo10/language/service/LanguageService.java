package ar.edu.austral.grupo10.language.service;

import ar.edu.austral.grupo10.language.engine.Console;
import ar.edu.austral.grupo10.language.engine.ExecutionResult;
import ar.edu.austral.grupo10.language.engine.LanguageEngine;
import ar.edu.austral.grupo10.language.engine.LanguageInfo;
import ar.edu.austral.grupo10.language.engine.Problem;
import ar.edu.austral.grupo10.language.engine.Rule;
import ar.edu.austral.grupo10.language.engine.RuleDefinition;
import ar.edu.austral.grupo10.language.engine.Rules;
import ar.edu.austral.grupo10.language.engine.TestResult;
import ar.edu.austral.grupo10.language.rules.RuleResolver;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Las operaciones del contrato. La usan el controller (HTTP) y los workers (cola), así un pedido se
 * valida igual venga de donde venga. Antes de llamar al engine valida, en este orden: campos y
 * versión ({@link InvalidRequestException}), reglas ({@code InvalidRulesException}) y código
 * ({@link InvalidCodeException}).
 */
public class LanguageService {

    static final String TIMEOUT_MESSAGE = "Tiempo de ejecución excedido";

    private final LanguageEngine engine;
    private final ExecutionLimiter limiter;

    public LanguageService(LanguageEngine engine, ExecutionLimiter limiter) {
        this.engine = engine;
        this.limiter = limiter;
    }

    public LanguageInfo info() {
        return engine.info();
    }

    /** Catálogo de reglas de lint. Sin {@code version} se usa la versión por defecto. */
    public List<RuleDefinition> lintRules(String version) {
        return engine.lintRules(supportedOrDefault(version));
    }

    /** Catálogo de reglas de formato. Sin {@code version} se usa la versión por defecto. */
    public List<RuleDefinition> formatRules(String version) {
        return engine.formatRules(supportedOrDefault(version));
    }

    public void requireValidCode(String content, String version) {
        requireFields(content, version);
        List<Problem> errors = engine.validate(content, version);
        if (!errors.isEmpty()) {
            throw new InvalidCodeException(errors);
        }
    }

    public List<Problem> lint(String content, String version, List<Rule> requested) {
        requireFields(content, version);
        Rules rules = RuleResolver.resolve(engine.lintRules(version), requested);
        requireValidCode(content, version);
        return engine.lint(content, version, rules);
    }

    public String format(String content, String version, List<Rule> requested) {
        requireFields(content, version);
        Rules rules = RuleResolver.resolve(engine.formatRules(version), requested);
        requireValidCode(content, version);
        return engine.format(content, version, rules);
    }

    public ExecutionResult execute(String content, String version, List<String> inputs) {
        requireValidCode(content, version);
        return limiter.run(
                () -> engine.execute(content, version, inputs),
                () -> ExecutionResult.failure(List.of(), TIMEOUT_MESSAGE));
    }

    public TestResult test(
            String content, String version, List<String> inputs, List<String> expectedOutputs) {
        requireValidCode(content, version);
        return limiter.run(
                () -> engine.test(content, version, inputs, expectedOutputs, output -> {}),
                () -> new TestResult(false, List.of(), TIMEOUT_MESSAGE));
    }

    /**
     * Ejecuta el código mostrando las salidas y pidiendo los inputs en el momento. Devuelve el
     * error de ejecución, si hubo. El límite de tiempo lo pone quien llama.
     */
    public Optional<String> run(String content, String version, Console console) {
        requireValidCode(content, version);
        return engine.run(content, version, console);
    }

    /** Igual que {@link #test}, pero avisa cada salida en el momento. Sin límite de tiempo. */
    public TestResult runTest(
            String content,
            String version,
            List<String> inputs,
            List<String> expectedOutputs,
            Consumer<String> onOutput) {
        requireValidCode(content, version);
        return engine.test(content, version, inputs, expectedOutputs, onOutput);
    }

    private String supportedOrDefault(String version) {
        String resolved = version == null ? engine.info().defaultVersion() : version;
        requireSupported(resolved);
        return resolved;
    }

    private void requireFields(String content, String version) {
        if (content == null) {
            throw new InvalidRequestException("Falta content");
        }
        if (version == null) {
            throw new InvalidRequestException("Falta version");
        }
        requireSupported(version);
    }

    private void requireSupported(String version) {
        LanguageInfo info = engine.info();
        if (!info.supports(version)) {
            throw new InvalidRequestException(
                    "La versión " + version + " no está soportada. Versiones: " + info.versions());
        }
    }
}
