package ar.edu.austral.grupo10.language.worker;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

/**
 * Pone a andar los consumidores junto con el servicio, cada uno en su hilo: así una cola larga de
 * tests no frena el lint. Para procesar más rápido se suman réplicas del servicio.
 *
 * <p>Si Redis no está disponible, el servicio sigue respondiendo por HTTP y los workers reintentan
 * hasta que vuelva.
 */
public class LanguageWorker implements SmartLifecycle {

    private static final Logger LOG = LoggerFactory.getLogger(LanguageWorker.class);
    private static final Duration PAUSE = Duration.ofSeconds(2);

    private final List<JobConsumer<?>> consumers;
    private final Runnable versionAnnouncement;
    private final Duration stopTimeout;

    private volatile boolean running;
    private ExecutorService executor;

    LanguageWorker(
            List<JobConsumer<?>> consumers, Runnable versionAnnouncement, Duration stopTimeout) {
        this.consumers = List.copyOf(consumers);
        this.versionAnnouncement = versionAnnouncement;
        this.stopTimeout = stopTimeout;
    }

    @Override
    public synchronized void start() {
        if (running) {
            return;
        }
        running = true;
        ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();
        threads.execute(this::announceVersion);
        consumers.forEach(consumer -> threads.execute(() -> consume(consumer)));
        executor = threads;
    }

    /**
     * Deja terminar el trabajo en curso. Lo que no llegue a terminar queda pendiente en la cola.
     */
    @Override
    public synchronized void stop() {
        if (!running) {
            return;
        }
        running = false;
        executor.shutdown();
        try {
            if (!executor.awaitTermination(stopTimeout.toMillis(), TimeUnit.MILLISECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    private void announceVersion() {
        while (running && !attempt(versionAnnouncement)) {
            pause();
        }
    }

    // Después de un error se vuelve a preparar la cola: si Redis se reinició vacío, el grupo ya no
    // existe y hay que crearlo de nuevo.
    private void consume(JobConsumer<?> consumer) {
        while (running) {
            boolean ready = attempt(consumer::prepare);
            while (running && ready) {
                ready = attempt(consumer::processNext);
            }
            if (running) {
                pause();
            }
        }
    }

    private boolean attempt(Runnable action) {
        try {
            action.run();
            return true;
        } catch (RuntimeException e) {
            if (running) {
                LOG.warn("Falló la conexión con la cola, se reintenta: {}", e.toString());
            }
            return false;
        }
    }

    private static void pause() {
        try {
            Thread.sleep(PAUSE);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
