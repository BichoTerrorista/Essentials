package essentials.whitelist;

import essentials.config.Dictionary;
import essentials.config.Language;
import essentials.config.YamlText;
import essentials.storage.BackgroundWriter;
import essentials.storage.Database;
import essentials.storage.SafeFiles;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Who may join while the whitelist is on. The names are kept in the table "whitelist" of the database, read
 * on startup and kept in memory, so the login thread never waits for the disk; whether it is on is
 * "whitelist-ativado" of config.yml.
 */
public final class WhitelistService {

    /** Read by the login thread, so it is replaced as a whole and never changed. */
    private record State(boolean on, Set<String> names) {
    }

    private final JavaPlugin plugin;
    /** Name in config.yml of the option that turns it on. */
    private final String option;
    private final BackgroundWriter writer;
    private volatile State state = new State(false, Set.of());
    private Database database;
    /** The old file could not be read: the server stays closed to everyone but operators until it is fixed. */
    private boolean locked;

    public WhitelistService(JavaPlugin plugin, BackgroundWriter writer) {
        this.plugin = plugin;
        this.option = Dictionary.of(plugin, "config.yml").active("whitelist-ativado");
        this.writer = writer;
    }

    /**
     * Creates the table, moves in the names of the earlier {@code whitelist.yml} and reads them; call once on
     * startup.
     *
     * @throws IllegalStateException when the database cannot be used
     */
    public void open(Database database, boolean on) {
        this.database = database;
        try {
            database.call(connection -> {
                try (Statement statement = connection.createStatement()) {
                    statement.execute("CREATE TABLE IF NOT EXISTS whitelist (name VARCHAR(32) NOT NULL PRIMARY KEY)");
                }
                importOldFile(connection);
                this.state = new State(on || this.locked, readAll(connection));
                return null;
            });
        } catch (SQLException exception) {
            throw new IllegalStateException(Language.of("Não foi possível ler a whitelist",
                    "Could not read the whitelist"), exception);
        }
        if (database.mysql()) {
            // Another server sharing the database may have changed the list.
            this.plugin.getServer().getAsyncScheduler().runAtFixedRate(this.plugin, task ->
                    database.submit(connection -> {
                        refresh(readAll(connection));
                        return null;
                    }).exceptionally(exception -> {
                        this.plugin.getSLF4JLogger().error(Language.of("Não foi possível atualizar a whitelist.",
                    "Could not refresh the whitelist."), exception);
                        return null;
                    }), 30, 30, TimeUnit.SECONDS);
        }
    }

    /** On /essentials reload: only whether it is on can change, the names are in the database. */
    public synchronized void load(boolean on) {
        this.state = new State(on || this.locked, this.state.names());
    }

    private synchronized void refresh(Set<String> names) {
        this.state = new State(this.state.on(), names);
    }

    public boolean on() {
        return this.state.on();
    }

    public boolean listed(String name) {
        return this.state.names().contains(key(name));
    }

    public List<String> names() {
        return this.state.names().stream().sorted().toList();
    }

    /** Turns it on or off and writes that into config.yml, keeping the comments. */
    public synchronized void turn(boolean on) {
        this.state = new State(on, this.state.names());
        File file = new File(this.plugin.getDataFolder(), "config.yml");
        // In the background, in order: the server thread does not wait for the disk.
        this.writer.run(() -> {
            try {
                String text = Files.readString(file.toPath());
                SafeFiles.write(file.toPath(), YamlText.set(text, this.option, on));
            } catch (IOException exception) {
                this.plugin.getSLF4JLogger().error(Language.of("Não foi possível escrever o estado da whitelist no config.yml",
                    "Could not write the whitelist state into config.yml"), exception);
            }
        });
    }

    /** @return false when the name already was there */
    public boolean add(String name) {
        return change(name, true);
    }

    /** @return false when the name was not there */
    public boolean remove(String name) {
        return change(name, false);
    }

    private synchronized boolean change(String name, boolean add) {
        String key = key(name);
        Set<String> names = new TreeSet<>(this.state.names());
        if (!(add ? names.add(key) : names.remove(key))) {
            return false;
        }
        this.state = new State(this.state.on(), Set.copyOf(names));
        // Queued on the database thread, so the server thread never waits for the disk.
        this.database.submit(connection -> {
            String sql = add ? "REPLACE INTO whitelist (name) VALUES (?)" : "DELETE FROM whitelist WHERE name = ?";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, key);
                statement.executeUpdate();
            }
            return null;
        }).exceptionally(exception -> {
            this.plugin.getSLF4JLogger().error(Language.of("Não foi possível salvar a whitelist.",
                    "Could not save the whitelist."), exception);
            return null;
        });
        return true;
    }

    private static Set<String> readAll(java.sql.Connection connection) throws SQLException {
        Set<String> names = new TreeSet<>();
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT name FROM whitelist")) {
            while (rows.next()) {
                names.add(rows.getString("name"));
            }
        }
        return Set.copyOf(names);
    }

    /** Moves the names of the earlier {@code whitelist.yml} into the database. */
    private void importOldFile(java.sql.Connection connection) throws SQLException {
        File file = new File(this.plugin.getDataFolder(), "whitelist.yml");
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (IOException | InvalidConfigurationException exception) {
            this.plugin.getSLF4JLogger().error(Language.of("whitelist.yml é inválido; corrija e reinicie o servidor.",
                    "whitelist.yml is invalid; fix it and restart."), exception);
            this.locked = true;
            return;
        }
        String verb = this.database.mysql() ? "INSERT IGNORE" : "INSERT OR IGNORE";
        try (PreparedStatement insert = connection.prepareStatement(verb + " INTO whitelist (name) VALUES (?)")) {
            for (String name : yaml.getStringList("jogadores")) {
                insert.setString(1, key(name));
                insert.executeUpdate();
            }
        }
        try {
            Files.move(file.toPath(), file.toPath().resolveSibling("whitelist.yml.importado"),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            this.plugin.getSLF4JLogger().error(Language.of("Não foi possível renomear whitelist.yml depois de importar.",
                    "Could not rename whitelist.yml after importing it."), exception);
        }
    }

    private static String key(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }
}