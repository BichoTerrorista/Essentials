package essentials.storage;

import essentials.config.Language;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Yes/no choices of the players (/tptoggle, /luz), in the table "player_prefs" of the database. Everything is
 * read on startup and kept in memory, so commands never wait for the disk; changes are queued and written in
 * order off the server thread.
 */
public final class PlayerPrefs implements Listener {

    private final JavaPlugin plugin;
    /** Player, then the name of the choice, then its value. */
    private final Map<UUID, Map<String, Boolean>> prefs = new ConcurrentHashMap<>();
    private Database database;

    public PlayerPrefs(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Creates the table and reads every choice; call once on startup.
     *
     * @throws IllegalStateException when the database cannot be used
     */
    public void open(Database database) {
        this.database = database;
        try {
            database.call(connection -> {
                try (Statement statement = connection.createStatement()) {
                    statement.execute("CREATE TABLE IF NOT EXISTS player_prefs (player VARCHAR(36) NOT NULL, "
                            + "name VARCHAR(32) NOT NULL, value BOOLEAN NOT NULL, PRIMARY KEY (player, name))");
                }
                try (Statement statement = connection.createStatement();
                        ResultSet rows = statement.executeQuery("SELECT * FROM player_prefs")) {
                    while (rows.next()) {
                        of(UUID.fromString(rows.getString("player")))
                                .put(rows.getString("name"), rows.getBoolean("value"));
                    }
                }
                return null;
            });
        } catch (SQLException exception) {
            throw new IllegalStateException(Language.of("Não foi possível ler as escolhas dos jogadores",
                    "Could not read the player choices"), exception);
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
                Map<String, Boolean> fresh = new ConcurrentHashMap<>();
                try (PreparedStatement select =
                        connection.prepareStatement("SELECT name, value FROM player_prefs WHERE player = ?")) {
                    select.setString(1, player.toString());
                    try (ResultSet rows = select.executeQuery()) {
                        while (rows.next()) {
                            fresh.put(rows.getString("name"), rows.getBoolean("value"));
                        }
                    }
                }
                this.prefs.put(player, fresh);
                return null;
            }).join();
        } catch (RuntimeException exception) {
            this.plugin.getSLF4JLogger().error(Language.of("Não foi possível ler as escolhas de {}.",
                    "Could not read the choices of {}."), player, exception);
        }
    }

    /**
     * The choice, or null when the player never made it. Versions that kept it in the player's own data (under
     * the same name) are moved into the database the first time the player is asked about.
     */
    public Boolean get(Player player, String name) {
        Boolean known = of(player.getUniqueId()).get(name);
        if (known != null) {
            return known;
        }
        NamespacedKey legacy = new NamespacedKey(this.plugin, name);
        Boolean old = player.getPersistentDataContainer().get(legacy, PersistentDataType.BOOLEAN);
        if (old == null) {
            return null;
        }
        player.getPersistentDataContainer().remove(legacy);
        set(player.getUniqueId(), name, old);
        return old;
    }

    /** True only when the choice was made and is yes. */
    public boolean is(Player player, String name) {
        return Boolean.TRUE.equals(get(player, name));
    }

    /** Remembers the choice now and saves it in the background. */
    public void set(UUID player, String name, boolean value) {
        of(player).put(name, value);
        write(player, name, "REPLACE INTO player_prefs (player, name, value) VALUES (?, ?, ?)", value);
    }

    /** Forgets the choice, so that the default applies again. */
    public void clear(UUID player, String name) {
        of(player).remove(name);
        write(player, name, "DELETE FROM player_prefs WHERE player = ? AND name = ?", null);
    }

    private void write(UUID player, String name, String sql, Boolean value) {
        this.database.submit(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, player.toString());
                statement.setString(2, name);
                if (value != null) {
                    statement.setBoolean(3, value);
                }
                statement.executeUpdate();
            }
            return null;
        }).exceptionally(exception -> {
            this.plugin.getSLF4JLogger().error(Language.of("Não foi possível salvar uma escolha de jogador.",
                    "Could not save a player choice."), exception);
            return null;
        });
    }

    private Map<String, Boolean> of(UUID player) {
        return this.prefs.computeIfAbsent(player, id -> new ConcurrentHashMap<>());
    }
}