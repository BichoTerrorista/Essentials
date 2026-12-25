package essentials.nick;

import essentials.command.CommandConfig;
import essentials.config.Language;
import essentials.storage.Database;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * The colors chosen with /nick, in the table "nicks" of the database. Everything is read on startup and kept
 * in memory; changes are queued and written off the server thread.
 */
public final class NickService implements Listener {

    /** What the player typed, and the result for the name they had then. */
    private record Choice(String written, String name, NickColor color) {
    }

    private final JavaPlugin plugin;
    private final Map<UUID, Choice> choices = new ConcurrentHashMap<>();
    private Database database;
    /** Off until the file of the command is read. */
    private volatile boolean enabled;
    private volatile String permission = "";

    public NickService(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Creates the table and reads every color; call once on startup.
     *
     * @throws IllegalStateException when the database cannot be used
     */
    public void open(Database database) {
        this.database = database;
        try {
            database.call(connection -> {
                try (Statement statement = connection.createStatement()) {
                    statement.execute("CREATE TABLE IF NOT EXISTS nicks (player VARCHAR(36) NOT NULL PRIMARY KEY, "
                            + "color VARCHAR(" + NickColor.MAX_LENGTH + ") NOT NULL)");
                }
                try (Statement statement = connection.createStatement();
                        ResultSet rows = statement.executeQuery("SELECT player, color FROM nicks")) {
                    while (rows.next()) {
                        remember(UUID.fromString(rows.getString("player")), rows.getString("color"));
                    }
                }
                return null;
            });
        } catch (SQLException exception) {
            throw new IllegalStateException(Language.of("Não foi possível ler as cores do /nick",
                    "Could not read the colors of /nick"), exception);
        }
    }

    /** Puts in use what the file of the command says. */
    public void rules(boolean enabled, String permission) {
        this.enabled = enabled;
        this.permission = permission;
    }

    /**
     * The colored name, or null when the player has none. Whoever loses the permission of the command (a VIP
     * that ended) goes back to the normal name, and the color returns along with the permission.
     */
    public NickColor of(OfflinePlayer player) {
        Choice choice = this.choices.get(player.getUniqueId());
        String name = player.getName();
        if (choice == null || name == null || !this.enabled
                || player instanceof Player online && !CommandConfig.allowed(online, this.permission)) {
            return null;
        }
        if (!name.equals(choice.name())) {
            choice = new Choice(choice.written(), name, NickColor.of(choice.written(), name));
            this.choices.put(player.getUniqueId(), choice);
        }
        return choice.color();
    }

    /** Value of %essentials_nick%: the name in the chosen color, or as it is. */
    public String placeholder(OfflinePlayer player) {
        if (player == null) {
            return "";
        }
        NickColor nick = of(player);
        String name = player.getName();
        return nick != null ? nick.legacy() : name == null ? "" : name;
    }

    /** @return the name in the new color, or null when the text is not only colors */
    public NickColor set(Player player, String written) {
        NickColor color = NickColor.of(written, player.getName());
        if (color == null) {
            return null;
        }
        String text = written.trim();
        this.choices.put(player.getUniqueId(), new Choice(text, player.getName(), color));
        save(player.getUniqueId(), text);
        return color;
    }

    /** Back to the normal name. */
    public void clear(Player player) {
        if (this.choices.remove(player.getUniqueId()) != null) {
            save(player.getUniqueId(), null);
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
                try (PreparedStatement select =
                        connection.prepareStatement("SELECT color FROM nicks WHERE player = ?")) {
                    select.setString(1, player.toString());
                    try (ResultSet rows = select.executeQuery()) {
                        if (rows.next()) {
                            remember(player, rows.getString("color"));
                        } else {
                            this.choices.remove(player);
                        }
                    }
                }
                return null;
            }).join();
        } catch (RuntimeException exception) {
            this.plugin.getSLF4JLogger().error(Language.of("Não foi possível ler a cor do nome de {}.",
                    "Could not read the name color of {}."), player, exception);
        }
    }

    /** The colors are only worked out when the player is needed. */
    private void remember(UUID player, String written) {
        this.choices.put(player, new Choice(written, null, null));
    }

    /** @param written null to delete */
    private void save(UUID player, String written) {
        this.database.submit(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(written == null
                    ? "DELETE FROM nicks WHERE player = ?" : "REPLACE INTO nicks (player, color) VALUES (?, ?)")) {
                statement.setString(1, player.toString());
                if (written != null) {
                    statement.setString(2, written);
                }
                statement.executeUpdate();
            }
            return null;
        }).exceptionally(exception -> {
            this.plugin.getSLF4JLogger().error(Language.of("Não foi possível salvar uma cor do /nick.",
                    "Could not save a color of /nick."), exception);
            return null;
        });
    }
}
