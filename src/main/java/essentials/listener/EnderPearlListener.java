package essentials.listener;

import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
import essentials.config.GeneralSettings;
import java.util.function.Supplier;
import org.bukkit.Material;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

/** Replaces the one second cooldown of the ender pearl with the configured one. */
public final class EnderPearlListener implements Listener {

    private final JavaPlugin plugin;
    private final Supplier<GeneralSettings> settings;

    public EnderPearlListener(JavaPlugin plugin, Supplier<GeneralSettings> settings) {
        this.plugin = plugin;
        this.settings = settings;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLaunch(PlayerLaunchProjectileEvent event) {
        int seconds = this.settings.get().rules().enderPearlCooldown();
        if (seconds <= 0 || !(event.getProjectile() instanceof EnderPearl)) {
            return;
        }
        Player player = event.getPlayer();
        // Next tick, because the game applies its own cooldown right after this event.
        player.getScheduler().run(this.plugin,
                task -> player.setCooldown(Material.ENDER_PEARL, seconds * 20), () -> { });
    }
}
