package essentials.listener;

import essentials.config.GeneralSettings;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;

/** Explosions break no blocks in the worlds of "explosao-mundos-protegidos". */
public final class ExplosionListener implements Listener {

    private final Supplier<GeneralSettings> settings;

    public ExplosionListener(Supplier<GeneralSettings> settings) {
        this.settings = settings;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntity(EntityExplodeEvent event) {
        protect(event.getLocation().getWorld(), event.blockList());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlock(BlockExplodeEvent event) {
        protect(event.getBlock().getWorld(), event.blockList());
    }

    private void protect(World world, List<Block> blocks) {
        if (this.settings.get().server().noExplosionWorlds().contains(world.getName().toLowerCase(Locale.ROOT))) {
            blocks.clear();
        }
    }
}
