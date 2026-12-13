package ar.edu.austral.grupo10.language.testapp;

import ar.edu.austral.grupo10.language.engine.LanguageEngine;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

// Un servicio de lenguaje mínimo, como lo va a armar cada lenguaje: solo declara su engine.
// Está en su propio paquete para que el component scan no levante el controller de language-core.
@SpringBootApplication
public class TestApplication {

    @Bean
    LanguageEngine fakeEngine() {
        return new FakeEngine();
    }
}
