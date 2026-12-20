package essentials.listener;

import essentials.back.BackService;
import essentials.config.GeneralSettings;
import java.util.function.Supplier;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

/** Records the places /back can return to. */
public final class BackListener implements Listener {

    private final BackService back;
    private final Supplier<GeneralSettings> settings;

    public BackListener(BackService back, Supplier<GeneralSettings> settings) {
        this.back = back;
        this.settings = settings;
    }

    /** Teleports by commands and plugins only; pearls, portals and the like are ordinary movement. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        PlayerTeleportEvent.TeleportCause cause = event.getCause();
        if (cause != PlayerTeleportEvent.TeleportCause.COMMAND
                && cause != PlayerTeleportEvent.TeleportCause.PLUGIN) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        // A nudge must not replace a place worth returning to.
        if (from.getWorld().equals(to.getWorld()) && from.distanceSquared(to) < 4) {
            return;
        }
        this.back.remember(event.getPlayer(), from);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        if (this.settings.get().rules().backDeath()) {
            this.back.remember(event.getPlayer(), event.getPlayer().getLocation());
        }
    }
}
