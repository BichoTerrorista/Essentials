package essentials.back;

import essentials.location.StoredLocation;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Where /back takes each player. Kept only in memory, so a teleport costs nothing: it is forgotten when the
 * server restarts.
 */
public final class BackService {

    private final Map<UUID, StoredLocation> last = new ConcurrentHashMap<>();
    /** Where earlier versions kept it, in the player's own data. */
    private final NamespacedKey legacy;

    public BackService(JavaPlugin plugin) {
        this.legacy = new NamespacedKey(plugin, "back");
    }

    public void remember(Player player, Location location) {
        this.last.put(player.getUniqueId(), StoredLocation.of(location));
        // Takes the old copy out of the player's data. Call only from the player's thread.
        if (player.getPersistentDataContainer().has(this.legacy)) {
            player.getPersistentDataContainer().remove(this.legacy);
        }
    }

    /** Empty when there is nowhere to go back to, or that world is not loaded. */
    public Optional<Location> last(Player player) {
        return Optional.ofNullable(this.last.get(player.getUniqueId())).flatMap(StoredLocation::toLocation);
    }
}