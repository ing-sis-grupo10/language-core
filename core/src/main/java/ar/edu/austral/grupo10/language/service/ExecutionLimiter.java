package ar.edu.austral.grupo10.language.service;

import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/**
 * Corta la respuesta de una ejecución que se pasa del tiempo máximo.
 *
 * <p>Limitación: Java no puede frenar un hilo a la fuerza. Al vencer el tiempo se interrumpe el
 * hilo, pero si el intérprete no lo chequea, el cálculo sigue corriendo en segundo plano. El límite
 * real de CPU y memoria lo ponen los recursos del contenedor.
 */
public class ExecutionLimiter implements AutoCloseable {

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final Duration timeout;

    public ExecutionLimiter(Duration timeout) {
        this.timeout = timeout;
    }

    /**
     * El resultado de {@code execution}, o el de {@code onTimeout} si no terminó a tiempo. Si la
     * ejecución lanza una excepción, se relanza (es un error del engine, no del código).
     */
    public <T> T run(Supplier<T> execution, Supplier<T> onTimeout) {
        Future<T> future = executor.submit(execution::get);
        try {
            return future.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            return onTimeout.get();
        } catch (ExecutionException e) {
            throw new IllegalStateException("Falló la ejecución en el engine", e.getCause());
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Se interrumpió la ejecución", e);
        }
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }
}
