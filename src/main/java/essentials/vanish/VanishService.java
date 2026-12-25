package essentials.vanish;

import essentials.command.CommandConfig;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Who is vanished. The choice is kept in the player's own data, so it is still there after
 * rejoining; the set holds the vanished players who are online.
 */
public final class VanishService {

    private final JavaPlugin plugin;
    private final NamespacedKey key;
    private final Set<UUID> online = ConcurrentHashMap.newKeySet();
    private volatile String usePermission = "essentials.vanish";
    private volatile String seePermission = "essentials.vanish.ver";
    private volatile Consumer<Player> actionbar = player -> { };

    public VanishService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "vanish");
    }

    /** Set by the command from its file. An empty {@code see} permission means nobody sees. */
    public void configure(String use, String see, Consumer<Player> bar) {
        this.usePermission = use;
        this.seePermission = see;
        this.actionbar = bar;
    }

    public boolean isVanished(Player player) {
        return this.online.contains(player.getUniqueId());
    }

    public boolean isVanished(UUID player) {
        return this.online.contains(player);
    }

    public int count() {
        return this.online.size();
    }

    public void set(Player player, boolean vanished) {
        if (vanished) {
            player.getPersistentDataContainer().set(this.key, PersistentDataType.BOOLEAN, true);
            hide(player);
        } else {
            player.getPersistentDataContainer().remove(this.key);
            show(player);
        }
    }

    /** Puts a returning player back into vanish, and hides the vanished ones from them. */
    public void restore(Player player) {
        boolean marked = player.getPersistentDataContainer().has(this.key);
        if (marked && CommandConfig.allowed(player, this.usePermission)) {
            hide(player);
        } else if (marked) {
            // Lost the permission while away.
            player.getPersistentDataContainer().remove(this.key);
        }
        if (this.online.isEmpty() || sees(player)) {
            return;
        }
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.equals(player) && isVanished(other)) {
                player.hidePlayer(this.plugin, other);
            }
        }
    }

    public void forget(Player player) {
        this.online.remove(player.getUniqueId());
    }

    private boolean sees(Player viewer) {
        String permission = this.seePermission;
        return !permission.isEmpty() && viewer.hasPermission(permission);
    }

    private void hide(Player player) {
        boolean already = !this.online.add(player.getUniqueId());
        player.setCollidable(false);
        player.setSleepingIgnored(true);
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (!viewer.equals(player)) {
                Runnable conceal = () -> {
                    if (isVanished(player) && !sees(viewer)) {
                        viewer.hidePlayer(this.plugin, player);
                    }
                };
                // At once when possible, so that someone joining vanished is never seen.
                if (Bukkit.isOwnedByCurrentRegion(viewer)) {
                    conceal.run();
                } else {
                    viewer.getScheduler().run(this.plugin, task -> conceal.run(), () -> { });
                }
            }
        }
        // Mobs that were already chasing would otherwise keep going.
        for (var entity : player.getNearbyEntities(32, 16, 32)) {
            if (entity instanceof Mob mob && player.equals(mob.getTarget())) {
                mob.setTarget(null);
            }
        }
        if (!already) {
            // The action bar fades after a few seconds, so it is sent again and again.
            player.getScheduler().runAtFixedRate(this.plugin, task -> {
                if (isVanished(player)) {
                    this.actionbar.accept(player);
                } else {
                    task.cancel();
                }
            }, () -> { }, 1, 20);
        }
    }

    private void show(Player player) {
        this.online.remove(player.getUniqueId());
        player.setCollidable(true);
        player.setSleepingIgnored(false);
        player.sendActionBar(net.kyori.adventure.text.Component.empty());
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (!viewer.equals(player)) {
                viewer.getScheduler().run(this.plugin, task -> viewer.showPlayer(this.plugin, player), () -> { });
            }
        }
    }
}
