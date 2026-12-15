package ar.edu.austral.grupo10.language.engine;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Lo que tiene que saber hacer un lenguaje. Es lo único que implementa cada servicio de lenguaje:
 * el controller, la validación de los pedidos y el manejo de errores los pone language-core.
 *
 * <p>Antes de llamar a cualquier método, language-core garantiza que:
 *
 * <ul>
 *   <li>{@code version} es una de las versiones de {@link #info()}.
 *   <li>Las {@link Rules} están validadas contra el catálogo de esa versión y completas: las reglas
 *       que no vinieron en el pedido tienen su valor por defecto.
 *   <li>En {@code lint}, {@code format}, {@code run}, {@code execute} y {@code test}, el código es
 *       válido: ya pasó por {@link #validate} sin errores.
 * </ul>
 *
 * <p>A cambio, cada implementación tiene que cumplir el contrato: posiciones de los {@link Problem}
 * desde 1, catálogos de reglas con valores coherentes con su tipo, y no guardar estado entre
 * pedidos. El kit de tests de contrato (language-tck) verifica todo esto.
 */
public interface LanguageEngine {

    /** Nombre, versiones soportadas y versión de la implementación. */
    LanguageInfo info();

    /** Catálogo de reglas de lint de una versión, con sus valores por defecto. */
    List<RuleDefinition> lintRules(String version);

    /** Catálogo de reglas de formato de una versión, con sus valores por defecto. */
    List<RuleDefinition> formatRules(String version);

    /**
     * Errores de léxico y sintaxis del código. Lista vacía = el código es válido. No ejecuta el
     * código.
     */
    List<Problem> validate(String content, String version);

    /** Violaciones de las reglas de lint. Cada {@link Problem} indica la regla que no se cumple. */
    List<Problem> lint(String content, String version, Rules rules);

    /** El código formateado con las reglas. */
    String format(String content, String version, Rules rules);

    /**
     * Ejecuta el código. Cada salida se imprime en {@code console} en el momento en que se produce,
     * y cada input se pide cuando hace falta.
     *
     * @return el error de ejecución, o vacío si terminó bien. No es una excepción: un programa que
     *     falla es un resultado posible
     */
    Optional<String> run(String content, String version, Console console);

    /** Ejecuta el código entregando los {@code inputs} en orden. Si faltan, es un error. */
    default ExecutionResult execute(String content, String version, List<String> inputs) {
        return execute(content, version, inputs, output -> {});
    }

    /** Igual, pero avisa cada salida en el momento en que se produce. */
    default ExecutionResult execute(
            String content, String version, List<String> inputs, Consumer<String> onOutput) {
        ReplayConsole console = new ReplayConsole(inputs, onOutput);
        String error;
        try {
            error = run(content, version, console).orElse(null);
        } catch (ReplayConsole.MissingInputException e) {
            error = e.getMessage();
        }
        return new ExecutionResult(console.outputs(), error);
    }

    /**
     * Ejecuta el código y decide si el test pasó. Por defecto pasa si no hubo error y las salidas
     * son exactamente las esperadas; un lenguaje puede redefinir qué significa pasar.
     */
    default TestResult test(
            String content,
            String version,
            List<String> inputs,
            List<String> expectedOutputs,
            Consumer<String> onOutput) {
        ExecutionResult result = execute(content, version, inputs, onOutput);
        boolean passed = result.succeeded() && result.outputs().equals(expectedOutputs);
        return new TestResult(passed, result.outputs(), result.error());
    }
}
