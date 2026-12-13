# language-core

Contrato común de los **servicios de lenguaje** de Snippet Searcher. Cada lenguaje es un servicio propio que
valida, lintea, formatea, ejecuta y testea código de ese lenguaje; Snippet Service les habla a todos igual
por HTTP. Esta librería trae ese contrato listo para los servicios en Java: el servicio de un lenguaje solo
implementa `LanguageEngine` y declara su engine.

El contrato HTTP está documentado en
[`snippet-searcher-infra/docs/contracts.md`](https://github.com/ing-sis-grupo10/snippet-searcher-infra/blob/dev/docs/contracts.md)
(sección "Servicios de lenguaje"), y la decisión de diseño en `docs/report.md` ("Los lenguajes como eje de
escalabilidad").

## Artefactos

| Artefacto | Para qué | Dónde se usa |
|---|---|---|
| `ar.edu.austral.grupo10.language:language-core` | Interfaz `LanguageEngine`, controller, DTOs, validación de reglas, errores, límite de ejecución y auto-configuración | `implementation` |
| `ar.edu.austral.grupo10.language:language-tck` | Kit de tests de contrato: `LanguageContractTest` | `testImplementation` |

## Cómo se arma un servicio de lenguaje

**1. Dependencias** (el servicio es una aplicación Spring Boot 4.1 con `spring-boot-starter-webmvc`):

```groovy
repositories {
    mavenCentral()
    maven {
        url = uri('https://maven.pkg.github.com/ing-sis-grupo10/language-core')
        credentials {
            username = project.findProperty('gpr.user') ?: System.getenv('GITHUB_ACTOR')
            password = project.findProperty('gpr.key') ?: System.getenv('GITHUB_TOKEN')
        }
    }
}

dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-webmvc'
    implementation 'ar.edu.austral.grupo10.language:language-core:1.0.0'

    testImplementation 'org.springframework.boot:spring-boot-starter-webmvc-test'
    testImplementation 'ar.edu.austral.grupo10.language:language-tck:1.0.0'
}
```

Spring es una dependencia opcional de language-core: la pone el servicio, así la librería no le impone
versiones.

**2. El engine.** Es lo único que se programa por lenguaje:

```java
public class MyLanguageEngine implements LanguageEngine {
    // info(), lintRules(version), formatRules(version), validate, lint, format, execute
    // test() es opcional: por defecto ejecuta y compara las salidas exactas
}
```

**3. Declararlo como bean.** Con eso, language-core registra solo los endpoints del contrato:

```java
@SpringBootApplication
public class MyLanguageServiceApplication {
    @Bean
    LanguageEngine engine() {
        return new MyLanguageEngine();
    }
}
```

**4. Pasar el TCK:**

```java
class MyLanguageContractTest extends LanguageContractTest {
    @Override
    protected ContractSamples samples() {
        return new ContractSamples(
                "1.0",                         // versión en la que valen los ejemplos
                "...",                         // código válido
                "...",                         // código con un error de sintaxis
                "...",                         // código que falla al ejecutarse
                new ContractSamples.Execution("...", List.of("input"), List.of("salida esperada")),
                null);                         // código que no termina (null si el lenguaje no tiene)
    }
}
```

**Configuración** (`application.yaml`, opcional):

```yaml
language:
  execution-timeout: 5s   # tiempo máximo de /execute y /test
```

## Qué hace language-core y qué hace el engine

Antes de llamar al engine, language-core valida cada pedido en este orden:

1. Campos y versión: falta `content` o `version`, o la versión no está en `info().versions()` → `400`.
2. Reglas: desconocidas, repetidas o con un valor que no corresponde a su tipo → `400`. Las que no vinieron
   (o vinieron con `value: null`) toman el valor por defecto del catálogo.
3. Código: llama a `validate` y, si hay errores → `422`.

Así el engine recibe siempre una versión soportada, reglas completas y (salvo en `validate`) código válido.
A cambio, el engine tiene que cumplir el contrato: posiciones desde 1, catálogos coherentes con sus tipos y
no guardar estado entre pedidos. El TCK lo verifica.

| Paquete | Contenido |
|---|---|
| `engine` | `LanguageEngine` y los tipos que usa (`LanguageInfo`, `Problem`, `RuleDefinition`, `Rules`, `ExecutionResult`, `TestResult`). Java puro, sin Spring |
| `dto` | Los JSON de pedidos y respuestas del contrato |
| `rules` | `RuleResolver`: valida y completa las reglas contra el catálogo |
| `web` | Controller, manejo de errores, límite de ejecución y auto-configuración |

## Limitaciones

- **Límite de ejecución.** Al vencer el tiempo, language-core responde con
  `error: "Tiempo de ejecución excedido"` (con `outputs` vacío) e interrumpe el hilo. Java no puede frenar
  un hilo a la fuerza: si el intérprete no chequea la interrupción, el cálculo sigue en segundo plano. El
  límite real de CPU y memoria lo ponen los recursos del contenedor.
- **Doble parseo.** Las operaciones validan el código antes de llamar al engine, así que el código se
  parsea dos veces. Un lenguaje con un parser caro puede guardar el resultado sin cambiar el contrato.

## Desarrollo

```sh
./gradlew build     # compila, corre los chequeos e instala el hook de pre-commit
./gradlew check     # tests + Spotless + Checkstyle + SpotBugs + cobertura (mínimo 80%)
```

| Módulo | Contenido |
|---|---|
| `core` | La librería. `core/src/testFixtures` tiene un lenguaje de prueba (`FakeEngine`) que usan los tests de `core` y del TCK; no se publica |
| `tck` | El kit de tests de contrato. Sus tests corren el TCK contra el lenguaje de prueba |

| Herramienta | Qué hace |
|---|---|
| Spotless | Formato (Google Java Format, estilo AOSP) |
| Checkstyle | Convenciones de nombres, imports y estilo |
| SpotBugs | Bugs comunes por análisis estático |
| JaCoCo | Cobertura mínima del 80% por módulo |
| Hook de pre-commit | `spotlessCheck`, Checkstyle y tests antes de cada commit. Se instala con `./gradlew build` |
| CI (`ci.yml`) | `./gradlew check` en cada pull request |

## Versiones y publicación

La versión de la librería sigue semver y es independiente de la versión del contrato (`contractVersion`
en `/info`):

- **patch** (1.0.x): arreglos que no cambian el comportamiento del contrato.
- **minor** (1.x.0): agregados compatibles (por ejemplo, un campo opcional nuevo).
- **major** (x.0.0): cambios incompatibles del contrato; también sube `contractVersion`.

Para publicar, desde `main` actualizado y con `gpr.user` / `gpr.key` (token con `write:packages`) en
`~/.gradle/gradle.properties`:

1. Cambiar `version` en `buildSrc/src/main/groovy/language.java-library-conventions.gradle` y mergear.
2. `./gradlew publish`
3. `git tag vX.Y.Z` y `git push origin vX.Y.Z`
