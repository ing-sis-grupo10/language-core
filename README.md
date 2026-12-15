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
    implementation 'ar.edu.austral.grupo10.language:language-core:2.0.0'

    testImplementation 'org.springframework.boot:spring-boot-starter-webmvc-test'
    testImplementation 'ar.edu.austral.grupo10.language:language-tck:2.0.0'
}
```

Spring es una dependencia opcional de language-core: la pone el servicio, así la librería no le impone
versiones.

**2. El engine.** Es lo único que se programa por lenguaje:

```java
public class MyLanguageEngine implements LanguageEngine {
    // info(), lintRules(version), formatRules(version), validate, lint, format, run
    // run() imprime y pide inputs por una Console; execute() y test() ya están hechos sobre run()
    // test() se puede redefinir: por defecto compara las salidas exactas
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
  live-timeout: 5m        # tiempo máximo de una ejecución en vivo, contando la espera al usuario
  worker:
    enabled: true         # false apaga los workers
    retry-after: 30s      # cuándo se retoma un pedido que nadie confirmó (más del doble de execution-timeout)
```

## Ejecución en vivo (WebSocket)

Para activarla, el servicio agrega `spring-boot-starter-websocket`. Cada conexión a `/run` es una ejecución, y
los mensajes son JSON con un campo `type`:

| Quién | Mensaje | Cuándo |
|---|---|---|
| Cliente | `{ type: "start", content, version }` | El primero: ejecuta el código |
| Cliente | `{ type: "start", content, version, inputs, expectedOutputs }` | El primero: corre un test |
| Servicio | `{ type: "output", text }` | En el momento en que se imprime |
| Servicio | `{ type: "input", text }` | El código necesita un input; `text` es el mensaje de `readInput` |
| Cliente | `{ type: "input", value }` | La respuesta |
| Servicio | `{ type: "end", error, passed }` | Al terminar; después cierra la conexión. `passed` solo en un test |

Si el cliente se desconecta o pasa `live-timeout`, la ejecución se corta.

## Seguir un pedido en los logs

Cada pedido lleva un identificador, `requestId`, que aparece en todos sus logs. Por HTTP y WebSocket viaja en el
header `X-Request-Id`; por la cola, en un campo `requestId` del mensaje, y el resultado sale con el mismo.

## Trabajos por cola (Redis Streams)

El lint y el formato masivos (#12, #15) y los tests automáticos (#16) llegan por Redis en vez de por HTTP.
Para activarlos, el servicio agrega `spring-boot-starter-data-redis` y configura `spring.data.redis.host`.
Sin esa dependencia, el servicio solo responde por HTTP.

| Lee de | Publica en |
|---|---|
| `lint-requests.<lenguaje>` | `lint-results` |
| `format-requests.<lenguaje>` | `format-results` |
| `test-requests.<lenguaje>` | `test-results` |
| | `language-versions`, al arrancar (#17) |

Cada mensaje lleva el JSON del contrato en el campo `payload`.

- **Cada pedido lo hace un solo worker.** Todas las réplicas leen con el mismo *consumer group*, así que para
  ir más rápido alcanza con sumar réplicas.
- **Se confirma al terminar.** El orden es procesar, publicar el resultado y recién ahí confirmar (`ACK`) y
  borrar el pedido. Si el worker se cae antes, el pedido queda pendiente y otro lo retoma pasado
  `retry-after`. Un resultado puede llegar repetido, nunca perderse.
- **Un pedido que siempre falla no frena al resto.** Después de 3 intentos se publica como fallido. Si el
  error es del pedido (una regla que no existe, por ejemplo) se informa enseguida, sin reintentar.
- **Ningún trabajo puede durar más que la mitad de `retry-after`**, para que nadie retome un pedido que otro
  todavía está procesando.
- **Si Redis no está**, el servicio sigue respondiendo por HTTP y los workers reintentan hasta que vuelva.

Para agregar una operación se implementa `JobHandler` y se declara como bean.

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
| `service` | `LanguageService`: las operaciones del contrato con sus validaciones y el límite de ejecución. Lo usan `web` y `worker` |
| `web` | Controller, manejo de errores y auto-configuración |
| `worker` | Consumo de la cola: `JobHandler` por operación, `JobConsumer` (reintentos y confirmación) y `JobQueue` (comandos de Redis) |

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

Los tests de los workers levantan un Redis con Testcontainers: necesitan Docker andando. Sin Docker se saltean
y la cobertura no llega al mínimo.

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

Para publicar:

1. Cambiar `version` en `buildSrc/src/main/groovy/language.java-library-conventions.gradle` y mergear a `main`.
2. Crear un release en GitHub con el tag `vX.Y.Z` sobre `main`. El workflow `publish.yml` corre los chequeos y publica `language-core` y `language-tck`.
