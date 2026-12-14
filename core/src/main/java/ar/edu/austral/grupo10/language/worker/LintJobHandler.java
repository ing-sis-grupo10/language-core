package ar.edu.austral.grupo10.language.worker;

import ar.edu.austral.grupo10.language.engine.Problem;
import ar.edu.austral.grupo10.language.service.InvalidCodeException;
import ar.edu.austral.grupo10.language.service.LanguageService;
import java.util.List;

public class LintJobHandler implements JobHandler<RulesJob> {

    private final LanguageService service;

    public LintJobHandler(LanguageService service) {
        this.service = service;
    }

    @Override
    public String operation() {
        return "lint";
    }

    @Override
    public Class<RulesJob> jobType() {
        return RulesJob.class;
    }

    @Override
    public LintResult process(RulesJob job) {
        List<Problem> problems = problems(job);
        return result(
                job,
                problems.isEmpty() ? LintResult.Status.VALID : LintResult.Status.INVALID,
                problems,
                null);
    }

    @Override
    public LintResult failed(RulesJob job, String reason) {
        return result(job, LintResult.Status.FAILED, List.of(), reason);
    }

    // Puede pasar al re-validar con una versión nueva del lenguaje (#17): el snippet era correcto
    // cuando se guardó y ahora el parser no lo acepta. Es un snippet inválido, no una falla.
    private List<Problem> problems(RulesJob job) {
        try {
            return service.lint(job.content(), job.version(), job.rules());
        } catch (InvalidCodeException e) {
            return e.errors();
        }
    }

    private LintResult result(
            RulesJob job, LintResult.Status status, List<Problem> violations, String error) {
        return new LintResult(
                service.info().language(),
                job.snippetId(),
                job.revision(),
                status,
                violations,
                error);
    }
}
