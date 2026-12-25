package essentials.kit;

import essentials.config.Language;
import essentials.storage.Database;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.OptionalLong;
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
 * When each player last claimed each kit, in the table "kit_claims" of the database. Everything is read on
 * startup and kept in memory, so commands never wait for the disk; changes are queued and written in order
 * off the server thread.
 */
public final class KitClaims implements Listener {

    private final JavaPlugin plugin;
    /** Player, then kit name, then the time of the claim in milliseconds. */
    private final Map<UUID, Map<String, Long>> claims = new ConcurrentHashMap<>();
    private Database database;

    public KitClaims(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Creates the table and reads every claim; call once on startup.
     *
     * @throws IllegalStateException when the database cannot be used
     */
    public void open(Database database) {
        this.database = database;
        try {
            database.call(connection -> {
                try (Statement statement = connection.createStatement()) {
                    statement.execute("CREATE TABLE IF NOT EXISTS kit_claims (player VARCHAR(36) NOT NULL, "
                            + "kit VARCHAR(64) NOT NULL, claimed_at BIGINT NOT NULL, PRIMARY KEY (player, kit))");
                }
                try (Statement statement = connection.createStatement();
                        ResultSet rows = statement.executeQuery("SELECT * FROM kit_claims")) {
                    while (rows.next()) {
                        of(UUID.fromString(rows.getString("player")))
                                .put(rows.getString("kit"), rows.getLong("claimed_at"));
                    }
                }
                return null;
            });
        } catch (SQLException exception) {
            throw new IllegalStateException(Language.of("Não foi possível ler os kits pegos",
                    "Could not read the kit claims"), exception);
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
                Map<String, Long> fresh = new ConcurrentHashMap<>();
                try (PreparedStatement select =
                        connection.prepareStatement("SELECT kit, claimed_at FROM kit_claims WHERE player = ?")) {
                    select.setString(1, player.toString());
                    try (ResultSet rows = select.executeQuery()) {
                        while (rows.next()) {
                            fresh.put(rows.getString("kit"), rows.getLong("claimed_at"));
                        }
                    }
                }
                this.claims.put(player, fresh);
                return null;
            }).join();
        } catch (RuntimeException exception) {
            this.plugin.getSLF4JLogger().error(Language.of("Não foi possível ler os kits pegos por {}.",
                    "Could not read the kit claims of {}."), player, exception);
        }
    }

    /**
     * The time of the last claim. Versions that kept it in the player's own data are moved into the database
     * the first time the player is asked about.
     */
    public OptionalLong last(Player player, String kit) {
        Long known = of(player.getUniqueId()).get(kit);
        if (known != null) {
            return OptionalLong.of(known);
        }
        NamespacedKey legacy = new NamespacedKey(this.plugin, "kit_" + kit);
        Long old = player.getPersistentDataContainer().get(legacy, PersistentDataType.LONG);
        if (old == null) {
            return OptionalLong.empty();
        }
        player.getPersistentDataContainer().remove(legacy);
        record(player.getUniqueId(), kit, old);
        return OptionalLong.of(old);
    }

    /** Remembers the claim now and saves it in the background. */
    public void record(UUID player, String kit, long when) {
        of(player).put(kit, when);
        this.database.submit(connection -> {
            try (PreparedStatement replace = connection.prepareStatement(
                    "REPLACE INTO kit_claims (player, kit, claimed_at) VALUES (?, ?, ?)")) {
                replace.setString(1, player.toString());
                replace.setString(2, kit);
                replace.setLong(3, when);
                replace.executeUpdate();
            }
            return null;
        }).exceptionally(exception -> {
            this.plugin.getSLF4JLogger().error(Language.of("Não foi possível salvar um kit pego.",
                    "Could not save a kit claim."), exception);
            return null;
        });
    }

    private Map<String, Long> of(UUID player) {
        return this.claims.computeIfAbsent(player, id -> new ConcurrentHashMap<>());
    }
}