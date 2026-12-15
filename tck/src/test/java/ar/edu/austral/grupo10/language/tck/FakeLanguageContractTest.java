package ar.edu.austral.grupo10.language.tck;

import ar.edu.austral.grupo10.language.testapp.TestApplication;
import java.util.List;
import org.springframework.boot.test.context.SpringBootTest;

// Corre el TCK contra el lenguaje de mentira de core: prueba que el TCK funciona y que
// language-core cumple el contrato. Es exactamente lo que va a hacer cada servicio de lenguaje.
@SpringBootTest(classes = TestApplication.class, properties = "language.execution-timeout=300ms")
class FakeLanguageContractTest extends LanguageContractTest {

    @Override
    protected ContractSamples samples() {
        return new ContractSamples(
                "1.1",
                "x",
                "ab!",
                "fail",
                new ContractSamples.Execution(
                        "ask ask", List.of("a", "b"), List.of("out:ask ask", "a", "b")),
                "sleep");
    }
}
