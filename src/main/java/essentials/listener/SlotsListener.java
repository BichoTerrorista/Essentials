package essentials.listener;

import essentials.config.GeneralSettings;
import essentials.config.ServerSettings;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

/**
 * The player limit of "Vagas", with places kept for who has the bypass. Permissions are only known
 * once the player is in, so the server lets everyone through and whoever has no place leaves at once.
 */
public final class SlotsListener implements Listener {

    private static final String BYPASS = "essentials.vagas.bypass";

    private final Plugin plugin;
    private final Supplier<GeneralSettings> settings;
    private final Set<UUID> refused = ConcurrentHashMap.newKeySet();

    public SlotsListener(Plugin plugin, Supplier<GeneralSettings> settings) {
        this.plugin = plugin;
        this.settings = settings;
    }

    /** A player on the way out: not to be announced or welcomed. */
    public boolean refused(Player player) {
        return this.refused.contains(player.getUniqueId());
    }

    /** Whether people may come in over the player limit; see {@link Compat#fullServer}. */
    public boolean enabled() {
        return this.settings.get().server().slots().enabled();
    }

    // First, so that the other join listeners already know.
    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        ServerSettings.Slots slots = this.settings.get().server().slots();
        if (!slots.enabled() || player.hasPermission(BYPASS)
                || Bukkit.getOnlinePlayers().size() - this.refused.size() <= slots.open()) {
            return;
        }
        this.refused.add(player.getUniqueId());
        event.joinMessage(null);
        player.getScheduler().run(this.plugin,
                task -> player.kick(this.settings.get().messages().render(player, slots.message())), () -> { });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        this.refused.remove(event.getPlayer().getUniqueId());
    }
}
