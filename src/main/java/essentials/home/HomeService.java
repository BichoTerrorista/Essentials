package essentials.home;

import essentials.config.Language;
import essentials.location.StoredLocation;
import essentials.storage.Database;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.regex.Pattern;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * The homes, stored in the table "homes" of {@code dados/database.db}. All of them are read on startup and kept in
 * memory, so commands never wait for the disk; changes are queued and written in order off the server thread.
 * Names ignore case. A home is private until its owner opens it to everyone.
 */
public final class HomeService implements Listener {

    private static final Pattern VALID_NAME = Pattern.compile("[a-z0-9_-]{1,32}");
    private static final String INSERT =
            " INTO homes (player, name, world, x, y, z, yaw, pitch, public_owner)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    /** @param publicOwner name of the owner when the home is open to everyone; null when it is private */
    private record Home(StoredLocation location, String publicOwner) {
    }

    private final JavaPlugin plugin;
    private final Map<UUID, Map<String, Home>> homes = new ConcurrentHashMap<>();
    /** Names, in lower case, of who has or had a public home. */
    private final Map<String, UUID> owners = new ConcurrentHashMap<>();
    private Database database;

    public HomeService(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public static String normalize(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    public static boolean validName(String name) {
        return VALID_NAME.matcher(normalize(name)).matches();
    }

    /**
     * Creates the table and reads every home; call once on startup, before the server accepts players.
     *
     * @throws IllegalStateException when the database cannot be used
     */
    public void open(Database database) {
        this.database = database;
        try {
            database.call(connection -> {
                try (Statement statement = connection.createStatement()) {
                    statement.execute("CREATE TABLE IF NOT EXISTS homes (player VARCHAR(36) NOT NULL, "
                            + "name VARCHAR(32) NOT NULL, world VARCHAR(255) NOT NULL, x DOUBLE NOT NULL, "
                            + "y DOUBLE NOT NULL, z DOUBLE NOT NULL, yaw DOUBLE NOT NULL, pitch DOUBLE NOT NULL, "
                            + "public_owner VARCHAR(32), PRIMARY KEY (player, name))");
                }
                addPublicColumn(connection);
                importOldFiles(connection);
                readAll(connection);
                return null;
            });
        } catch (SQLException exception) {
            throw new IllegalStateException(Language.of("Não foi possível ler as homes",
                    "Could not read the homes"), exception);
        }
    }

    /**
     * With a database shared by several servers, what another one saved is read when the player joins.
     * This event already runs off the server thread, so waiting for the queue here is fine.
     */
    @EventHandler
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        if (this.database == null || !this.database.mysql()) {
            return;
        }
        UUID player = event.getUniqueId();
        try {
            this.database.submit(connection -> {
                refresh(connection, player);
                return null;
            }).join();
        } catch (RuntimeException exception) {
            this.plugin.getSLF4JLogger().error(Language.of("Não foi possível ler as homes de {}.",
                    "Could not read the homes of {}."), player, exception);
        }
    }

    private void refresh(Connection connection, UUID player) throws SQLException {
        Map<String, Home> fresh = new ConcurrentSkipListMap<>();
        try (PreparedStatement select = connection.prepareStatement("SELECT * FROM homes WHERE player = ?")) {
            select.setString(1, player.toString());
            try (ResultSet rows = select.executeQuery()) {
                while (rows.next()) {
                    fresh.put(rows.getString("name"), read(player, rows));
                }
            }
        }
        this.homes.put(player, fresh);
    }

    /**
     * Finds who has public homes by name, online or not. With a database shared by several servers, what
     * the owner did in another one is read first.
     *
     * @return completed with the owner, or with {@code null} when nobody with that name has any
     */
    public CompletableFuture<UUID> findOwner(String name) {
        Player online = this.plugin.getServer().getPlayerExact(name);
        if (online != null) {
            return CompletableFuture.completedFuture(online.getUniqueId());
        }
        String key = name.toLowerCase(Locale.ROOT);
        if (!this.database.mysql()) {
            return CompletableFuture.completedFuture(this.owners.get(key));
        }
        return this.database.submit(connection -> {
            UUID owner = this.owners.get(key);
            try (PreparedStatement select =
                    connection.prepareStatement("SELECT player FROM homes WHERE LOWER(public_owner) = ? LIMIT 1")) {
                select.setString(1, key);
                try (ResultSet rows = select.executeQuery()) {
                    if (rows.next()) {
                        owner = UUID.fromString(rows.getString("player"));
                    }
                }
            }
            if (owner != null) {
                refresh(connection, owner);
            }
            return owner;
        });
    }

    /** What is known without asking the database; for suggestions. */
    public List<String> knownPublicNames(String ownerName) {
        Player online = this.plugin.getServer().getPlayerExact(ownerName);
        UUID owner = online != null ? online.getUniqueId() : this.owners.get(ownerName.toLowerCase(Locale.ROOT));
        return owner == null ? List.of() : names(owner).stream().filter(name -> isPublic(owner, name)).toList();
    }

    public boolean isPublic(UUID player, String name) {
        Home home = of(player).get(normalize(name));
        return home != null && home.publicOwner() != null;
    }

    /** @param ownerName name of the player, to open the home to everyone; null to make it private */
    public void setPublic(UUID player, String name, String ownerName) {
        String key = normalize(name);
        Home home = of(player).computeIfPresent(key, (id, old) -> new Home(old.location(), ownerName));
        if (home == null) {
            return;
        }
        remember(player, home);
        write(connection -> {
            try (PreparedStatement update =
                    connection.prepareStatement("UPDATE homes SET public_owner = ? WHERE player = ? AND name = ?")) {
                update.setString(1, ownerName);
                update.setString(2, player.toString());
                update.setString(3, key);
                update.executeUpdate();
            }
        });
    }

    private void remember(UUID player, Home home) {
        if (home.publicOwner() != null) {
            this.owners.put(home.publicOwner().toLowerCase(Locale.ROOT), player);
        }
    }

    public List<String> names(UUID player) {
        return List.copyOf(of(player).keySet());
    }

    /** @return the home, or {@code null} */
    public StoredLocation find(UUID player, String name) {
        Home home = of(player).get(normalize(name));
        return home == null ? null : home.location();
    }

    /** Creates the home, private, or moves it when the name is taken. */
    public void set(UUID player, String name, StoredLocation location) {
        String key = normalize(name);
        Home home = of(player).compute(key,
                (id, old) -> new Home(location, old == null ? null : old.publicOwner()));
        write(connection -> insert(connection, "REPLACE", player, key, home));
    }

    /** @return false when there was no home with that name */
    public boolean remove(UUID player, String name) {
        String key = normalize(name);
        if (of(player).remove(key) == null) {
            return false;
        }
        write(connection -> {
            try (PreparedStatement delete =
                    connection.prepareStatement("DELETE FROM homes WHERE player = ? AND name = ?")) {
                delete.setString(1, player.toString());
                delete.setString(2, key);
                delete.executeUpdate();
            }
        });
        return true;
    }

    private Map<String, Home> of(UUID player) {
        return this.homes.computeIfAbsent(player, id -> new ConcurrentSkipListMap<>());
    }

    private interface Change {
        void apply(Connection connection) throws SQLException;
    }

    /** Queued on the database thread, so the server thread never waits for the disk. */
    private void write(Change change) {
        this.database.submit(connection -> {
            change.apply(connection);
            return null;
        }).exceptionally(exception -> {
            this.plugin.getSLF4JLogger().error(Language.of("Não foi possível salvar uma home.",
                    "Could not save a home."), exception);
            return null;
        });
    }

    private static void insert(Connection connection, String verb, UUID player, String name, Home home)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(verb + INSERT)) {
            StoredLocation location = home.location();
            insert.setString(1, player.toString());
            insert.setString(2, name);
            insert.setString(3, location.world());
            insert.setDouble(4, location.x());
            insert.setDouble(5, location.y());
            insert.setDouble(6, location.z());
            insert.setDouble(7, location.yaw());
            insert.setDouble(8, location.pitch());
            insert.setString(9, home.publicOwner());
            insert.executeUpdate();
        }
    }

    private Home read(UUID player, ResultSet rows) throws SQLException {
        Home home = new Home(new StoredLocation(rows.getString("world"), rows.getDouble("x"), rows.getDouble("y"),
                rows.getDouble("z"), rows.getFloat("yaw"), rows.getFloat("pitch")), rows.getString("public_owner"));
        remember(player, home);
        return home;
    }

    /** The table of earlier versions does not have it; the homes in it stay private. */
    private static void addPublicColumn(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            try (ResultSet none = statement.executeQuery("SELECT * FROM homes WHERE 1 = 0")) {
                ResultSetMetaData columns = none.getMetaData();
                for (int i = 1; i <= columns.getColumnCount(); i++) {
                    if (columns.getColumnName(i).equalsIgnoreCase("public_owner")) {
                        return;
                    }
                }
            }
            statement.execute("ALTER TABLE homes ADD COLUMN public_owner VARCHAR(32)");
        }
    }

    private void readAll(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT * FROM homes")) {
            while (rows.next()) {
                UUID player = UUID.fromString(rows.getString("player"));
                of(player).put(rows.getString("name"), read(player, rows));
            }
        }
    }

    /** Moves the homes of the earlier one-file-per-player format into the database. */
    private void importOldFiles(Connection connection) throws SQLException {
        File[] files = new File(this.plugin.getDataFolder(), "homes")
                .listFiles((folder, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }
        // What is already in the database is newer than the file.
        String verb = this.database.mysql() ? "INSERT IGNORE" : "INSERT OR IGNORE";
        for (File file : files) {
            try {
                UUID player = UUID.fromString(file.getName().substring(0, file.getName().length() - 4));
                YamlConfiguration yaml = new YamlConfiguration();
                yaml.load(file);
                for (String name : yaml.getKeys(false)) {
                    ConfigurationSection section = yaml.getConfigurationSection(name);
                    StoredLocation location = section == null ? null : StoredLocation.read(section).orElse(null);
                    if (location != null) {
                        insert(connection, verb, player, normalize(name), new Home(location, null));
                    }
                }
                Files.move(file.toPath(), file.toPath().resolveSibling(file.getName() + ".importado"));
            } catch (IOException | IllegalArgumentException
                    | org.bukkit.configuration.InvalidConfigurationException exception) {
                this.plugin.getSLF4JLogger().error(Language.of("Não foi possível importar {}.",
                    "Could not import {}."), file, exception);
            }
        }
    }
}