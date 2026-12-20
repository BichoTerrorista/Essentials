package essentials.listener;

import essentials.invsee.InvseeHolder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Moves the items of /invsee by hand. Clicks on the menu are always cancelled and redone against
 * the target's inventory as it is at that moment.
 */
public final class InvseeListener implements Listener {

    private final JavaPlugin plugin;

    public InvseeListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof InvseeHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player viewer) || !holder.editable()) {
            event.setCancelled(true);
            return;
        }
        boolean onMenu = event.getRawSlot() >= 0 && event.getRawSlot() < InvseeHolder.SIZE;
        ClickType click = event.getClick();
        // Own inventory: only the clicks that reach into the menu need care.
        if (!onMenu && !click.isShiftClick() && click != ClickType.DOUBLE_CLICK) {
            return;
        }
        event.setCancelled(true);
        if (!holder.stillValid()) {
            viewer.getScheduler().run(this.plugin, task -> viewer.closeInventory(), () -> { });
            return;
        }

        if (onMenu) {
            moveMenuItem(event, holder, viewer, click);
        } else if (click.isShiftClick()) {
            giveToTarget(event, holder);
        }
        holder.refresh();
    }

    private void moveMenuItem(InventoryClickEvent event, InvseeHolder holder, Player viewer, ClickType click) {
        int menuSlot = event.getRawSlot();
        int slot = InvseeHolder.targetSlot(menuSlot);
        if (slot < 0) {
            return;
        }
        PlayerInventory inventory = holder.target().getInventory();
        ItemStack live = copy(inventory.getItem(slot));
        ItemStack cursor = copy(event.getView().getCursor());

        if (click.isShiftClick()) {
            if (!live.isEmpty()) {
                ItemStack rest = viewer.getInventory().addItem(live).get(0);
                inventory.setItem(slot, rest);
            }
            return;
        }
        if (click != ClickType.LEFT && click != ClickType.RIGHT) {
            return;
        }
        boolean one = click == ClickType.RIGHT;

        if (cursor.isEmpty()) {
            if (live.isEmpty()) {
                return;
            }
            // Left takes everything, right takes half.
            int taken = one ? (live.getAmount() + 1) / 2 : live.getAmount();
            cursor = live.asQuantity(taken);
            live = live.getAmount() == taken ? ItemStack.empty() : live.asQuantity(live.getAmount() - taken);
        } else if (!InvseeHolder.fits(menuSlot, cursor)) {
            return;
        } else if (live.isEmpty() || live.isSimilar(cursor)) {
            int already = live.isEmpty() ? 0 : live.getAmount();
            int moved = Math.min(one ? 1 : cursor.getAmount(), cursor.getMaxStackSize() - already);
            if (moved <= 0) {
                return;
            }
            live = cursor.asQuantity(already + moved);
            cursor = cursor.getAmount() == moved ? ItemStack.empty() : cursor.asQuantity(cursor.getAmount() - moved);
        } else {
            ItemStack swapped = live;
            live = cursor;
            cursor = swapped;
        }
        inventory.setItem(slot, live);
        event.getView().setCursor(cursor);
    }

    /** Shift click in the viewer's own inventory: into the target's storage, what fits. */
    private void giveToTarget(InventoryClickEvent event, InvseeHolder holder) {
        ItemStack item = copy(event.getCurrentItem());
        if (item.isEmpty() || event.getClickedInventory() == null) {
            return;
        }
        ItemStack rest = holder.target().getInventory().addItem(item).get(0);
        event.getClickedInventory().setItem(event.getSlot(), rest);
    }

    private static ItemStack copy(ItemStack item) {
        return item == null || item.isEmpty() ? ItemStack.empty() : item.clone();
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof InvseeHolder
                && event.getRawSlots().stream().anyMatch(slot -> slot < InvseeHolder.SIZE)) {
            event.setCancelled(true);
        }
    }

    /** Closed at once: the inventory of who left is already saved. */
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            viewer.getScheduler().run(this.plugin, task -> {
                if (viewer.getOpenInventory().getTopInventory().getHolder() instanceof InvseeHolder holder
                        && holder.target().equals(event.getPlayer())) {
                    viewer.closeInventory();
                }
            }, () -> { });
        }
    }
}
