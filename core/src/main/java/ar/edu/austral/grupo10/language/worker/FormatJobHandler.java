package ar.edu.austral.grupo10.language.worker;

import ar.edu.austral.grupo10.language.service.LanguageService;

public class FormatJobHandler implements JobHandler<RulesJob> {

    private final LanguageService service;

    public FormatJobHandler(LanguageService service) {
        this.service = service;
    }

    @Override
    public String operation() {
        return "format";
    }

    @Override
    public Class<RulesJob> jobType() {
        return RulesJob.class;
    }

    @Override
    public FormatResult process(RulesJob job) {
        String formatted = service.format(job.content(), job.version(), job.rules());
        return result(job, FormatResult.Status.DONE, formatted, null);
    }

    @Override
    public FormatResult failed(RulesJob job, String reason) {
        return result(job, FormatResult.Status.FAILED, null, reason);
    }

    private FormatResult result(
            RulesJob job, FormatResult.Status status, String content, String error) {
        return new FormatResult(
                service.info().language(), job.snippetId(), job.revision(), status, content, error);
    }
}
