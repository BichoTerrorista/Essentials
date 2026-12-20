package essentials.storage;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * One thread that writes and deletes files in the order they were asked for, so that the server thread never
 * waits for the disk. The tasks handle (and log) their own errors.
 */
public final class BackgroundWriter {

    /** Null when the tasks run right where they are asked for. */
    private final ExecutorService executor;

    private BackgroundWriter(ExecutorService executor) {
        this.executor = executor;
    }

    public static BackgroundWriter start() {
        return new BackgroundWriter(Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "Essentials-files");
            thread.setDaemon(true);
            return thread;
        }));
    }

    /** Runs everything at once, in the calling thread: for tests, which read the files right after. */
    public static BackgroundWriter inline() {
        return new BackgroundWriter(null);
    }

    public void run(Runnable task) {
        if (this.executor == null) {
            task.run();
        } else {
            this.executor.execute(task);
        }
    }

    /** Waits (up to 10 seconds) for what is queued; for tests and before reading what was just written. */
    public void flush() {
        if (this.executor == null) {
            return;
        }
        try {
            this.executor.submit(() -> { }).get(10, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException exception) {
            // Nothing to do: the tasks report their own failures.
        }
    }

    /** Finishes the queue (up to 10 seconds); the last thing on shutdown. */
    public void close() {
        if (this.executor == null) {
            return;
        }
        this.executor.shutdown();
        try {
            if (!this.executor.awaitTermination(10, TimeUnit.SECONDS)) {
                this.executor.shutdownNow();
            }
        } catch (InterruptedException exception) {
            this.executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}