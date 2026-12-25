package essentials.listener;

import essentials.stack.ItemStackService;
import org.bukkit.Statistic;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemMergeEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/**
 * Joins the items on the ground. Whoever collects one that holds more than a pack is served here, because
 * the game would take the pack it sees and throw the rest away.
 */
public final class ItemStackListener implements Listener {

    private final Plugin plugin;
    private final ItemStackService stacks;

    public ItemStackListener(Plugin plugin, ItemStackService stacks) {
        this.plugin = plugin;
        this.stacks = stacks;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawn(ItemSpawnEvent event) {
        this.stacks.watch(event.getEntity());
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (entity instanceof Item item) {
                this.stacks.refresh(item);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMerge(ItemMergeEvent event) {
        Item item = event.getEntity();
        Item target = event.getTarget();
        if (this.stacks.enabled() && this.stacks.joinable(item) && this.stacks.joinable(target)) {
            event.setCancelled(true);
            this.stacks.join(item, target);
        } else if (this.stacks.ours(item) || this.stacks.ours(target)) {
            event.setCancelled(true);
        }
    }

    // These two also with the option off: items that hold more than a pack may still be around.
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        Item item = event.getItem();
        if (!this.stacks.ours(item)) {
            return;
        }
        // During this event the item only shows the part that fits.
        int seen = item.getItemStack().getAmount() + event.getRemaining();
        if (!this.stacks.oversized(item, seen)) {
            if (event.getRemaining() > 0) {
                item.getScheduler().run(this.plugin, task -> this.stacks.refresh(item), null);
            }
            return;
        }
        event.setCancelled(true);
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        int total = this.stacks.stored(item);
        ItemStack kind = item.getItemStack().clone();
        int taken = ItemStackService.store(player.getInventory(), kind, total);
        if (taken <= 0) {
            return;
        }
        // The client takes the item away once its whole amount was collected.
        player.playPickupItemAnimation(item, taken == total ? kind.getMaxStackSize() : 0);
        player.incrementStatistic(Statistic.PICKUP, kind.getType(), taken);
        this.stacks.set(item, total - taken);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHopper(InventoryPickupItemEvent event) {
        Item item = event.getItem();
        if (!this.stacks.ours(item)) {
            return;
        }
        int total = this.stacks.total(item);
        if (total <= item.getItemStack().getAmount()) {
            // The text follows on the next look at the item: a full hopper asks again on every tick.
            return;
        }
        event.setCancelled(true);
        int taken = ItemStackService.store(event.getInventory(), item.getItemStack(), total);
        if (taken > 0) {
            this.stacks.set(item, total - taken);
        }
    }
}
