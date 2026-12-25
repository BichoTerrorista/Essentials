package essentials.listener;

import com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent;
import essentials.config.GeneralSettings;
import java.util.function.Supplier;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Keeps players from earning advancements. The ones without an icon are left alone: they are not
 * shown to anyone, and the game uses them to unlock the recipes of the recipe book.
 */
public final class AdvancementListener implements Listener {

    private final Supplier<GeneralSettings> settings;

    public AdvancementListener(Supplier<GeneralSettings> settings) {
        this.settings = settings;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onProgress(PlayerAdvancementCriterionGrantEvent event) {
        if (this.settings.get().rules().noAdvancements() && event.getAdvancement().getDisplay() != null) {
            event.setCancelled(true);
        }
    }
}
