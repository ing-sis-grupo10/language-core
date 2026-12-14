package ar.edu.austral.grupo10.language.worker;

import ar.edu.austral.grupo10.language.engine.TestResult;
import ar.edu.austral.grupo10.language.service.LanguageService;
import java.util.List;

public class TestJobHandler implements JobHandler<TestJob> {

    private final LanguageService service;

    public TestJobHandler(LanguageService service) {
        this.service = service;
    }

    @Override
    public String operation() {
        return "test";
    }

    @Override
    public Class<TestJob> jobType() {
        return TestJob.class;
    }

    @Override
    public TestJobResult process(TestJob job) {
        return result(
                job,
                service.test(job.content(), job.version(), job.inputs(), job.expectedOutputs()));
    }

    @Override
    public TestJobResult failed(TestJob job, String reason) {
        return result(job, new TestResult(false, List.of(), reason));
    }

    private TestJobResult result(TestJob job, TestResult result) {
        return new TestJobResult(
                service.info().language(),
                job.snippetId(),
                job.testId(),
                job.revision(),
                result.passed(),
                result.outputs(),
                result.error());
    }
}
