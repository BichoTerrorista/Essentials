package essentials.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import essentials.config.DatabaseSettings;
import essentials.config.FileLayout;
import essentials.config.Language;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Connection pool (HikariCP) over SQLite or MySQL plus the thread that runs every query.
 * Nothing here may be called from the server thread except {@link #submit}, which only queues the work.
 * The queries run one after the other, in the order they were queued, so a change never overtakes an earlier one.
 * SQLite runs with one connection in WAL mode (the database, "-wal" and "-shm" files), which keeps what was
 * written even when the server is killed; MySQL uses the configured pool size.
 */
public final class Database {

    @FunctionalInterface
    public interface Work<T> {
        T run(Connection connection) throws SQLException;
    }

    private final HikariDataSource pool;
    private final ExecutorService executor;
    private final boolean mysql;

    private Database(HikariDataSource pool, ExecutorService executor, boolean mysql) {
        this.pool = pool;
        this.executor = executor;
        this.mysql = mysql;
    }

    /** Opens the pool. Runs once at startup and fails fast with a clear error. */
    public static Database open(JavaPlugin plugin, DatabaseSettings s) throws SQLException {
        HikariConfig config = new HikariConfig();
        config.setPoolName("Essentials-DB");
        config.setConnectionTimeout(10_000L);
        int size;
        if (s.mysql()) {
            size = Math.max(1, Math.min(32, s.poolSize()));
            config.setJdbcUrl("jdbc:mysql://" + s.host() + ":" + s.port() + "/" + s.name()
                    + "?useUnicode=true&characterEncoding=utf8");
            config.setUsername(s.user());
            config.setPassword(s.password());
            config.addDataSourceProperty("cachePrepStmts", "true");
            config.addDataSourceProperty("prepStmtCacheSize", "100");
            config.addDataSourceProperty("prepStmtCacheSqlLimit", "512");
            config.setMaxLifetime(1_800_000L);
        } else {
            size = 1;
            File file = new File(plugin.getDataFolder(), Language.file(FileLayout.DATABASE));
            File dir = file.getParentFile();
            if (!dir.isDirectory() && !dir.mkdirs()) {
                throw new SQLException(Language.of("Não foi possível criar ",
                    "Could not create ") + dir);
            }
            // The name the database had before.
            File old = new File(plugin.getDataFolder(), "homes.db");
            if (old.exists() && !file.exists()) {
                try {
                    Files.move(old.toPath(), file.toPath());
                } catch (IOException exception) {
                    throw new SQLException(Language.of("Não foi possível renomear ",
                    "Could not rename ") + old + ": " + exception.getMessage(), exception);
                }
            }
            config.setJdbcUrl("jdbc:sqlite:" + file.getAbsolutePath());
            config.addDataSourceProperty("journal_mode", "WAL");
            // Each change is on the disk before the next one: a power cut does not undo what was saved.
            // Only the database thread waits for it.
            config.addDataSourceProperty("synchronous", "FULL");
            config.addDataSourceProperty("busy_timeout", "5000");
        }
        config.setMaximumPoolSize(size);
        config.setMinimumIdle(1);

        HikariDataSource pool;
        try {
            pool = new HikariDataSource(config);
        } catch (RuntimeException exception) {
            throw new SQLException(Language.of("sem conexão com o ", "no connection to ") + (s.mysql() ? "MySQL" : "SQLite") + ": " + exception.getMessage(), exception);
        }
        ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "Essentials-DB");
            thread.setDaemon(true);
            return thread;
        });
        return new Database(pool, executor, s.mysql());
    }

    public boolean mysql() {
        return this.mysql;
    }

    /** Queues the work on the database thread; safe to call from the server thread. */
    public <T> CompletableFuture<T> submit(Work<T> work) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return call(work);
            } catch (SQLException exception) {
                throw new CompletionException(exception);
            }
        }, this.executor);
    }

    /** Runs the work on the calling thread. Only for threads that may block (startup, async pre-login). */
    public <T> T call(Work<T> work) throws SQLException {
        try (Connection connection = this.pool.getConnection()) {
            return work.run(connection);
        }
    }

    /** Finishes the queued writes (up to 10 seconds) and closes the pool. */
    public void close() {
        this.executor.shutdown();
        try {
            if (!this.executor.awaitTermination(10, TimeUnit.SECONDS)) {
                this.executor.shutdownNow();
            }
        } catch (InterruptedException exception) {
            this.executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        this.pool.close();
    }
}