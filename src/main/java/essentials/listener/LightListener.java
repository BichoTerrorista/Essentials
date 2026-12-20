package essentials.listener;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import essentials.config.GeneralSettings;
import essentials.light.LightService;
import java.util.function.Supplier;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/** Night vision on join, and again after dying, which removes every effect. */
public final class LightListener implements Listener {

    private final LightService light;
    private final Supplier<GeneralSettings> settings;

    public LightListener(LightService light, Supplier<GeneralSettings> settings) {
        this.light = light;
        this.settings = settings;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        this.light.restore(event.getPlayer(), this.settings.get().lightOnJoin());
    }

    @EventHandler
    public void onPostRespawn(PlayerPostRespawnEvent event) {
        this.light.restore(event.getPlayer(), this.settings.get().lightOnJoin());
    }
}
