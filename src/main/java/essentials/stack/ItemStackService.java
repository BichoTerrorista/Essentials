package essentials.stack;

import essentials.compat.Compat;
import essentials.config.GeneralSettings;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Items on the ground that stand for more than a full pack. The game cannot save an item with an amount
 * over 99, so the item itself never goes over a pack: the real amount is kept beside it, in the entity.
 */
public final class ItemStackService {

    /** Long enough for the item to land, and for the plugin that dropped it to say what it is for. */
    private static final long FIRST_LOOK = 10;
    private static final long INTERVAL = 60;
    /** Players' drops wait 40 ticks; plugins that show an item use a delay that never ends. */
    private static final int LONGEST_DELAY = 200;

    private final Plugin plugin;
    private final NamespacedKey amountKey;
    private final Supplier<StackSettings> stacks;
    private final Supplier<GeneralSettings> settings;
    // Concurrent: on Folia each region has its own thread.
    private final Set<UUID> watched = ConcurrentHashMap.newKeySet();

    public ItemStackService(Plugin plugin, Supplier<StackSettings> stacks, Supplier<GeneralSettings> settings) {
        this.plugin = plugin;
        this.amountKey = new NamespacedKey(plugin, "item_amount");
        this.stacks = stacks;
        this.settings = settings;
    }

    public boolean enabled() {
        return this.stacks.get().items().enabled();
    }

    /** Joins the item to the ones around it, now and whenever it is somewhere else. */
    public void watch(Item item) {
        UUID id = item.getUniqueId();
        if (enabled() && this.watched.add(id)) {
            ScheduledTask task = item.getScheduler().runAtFixedRate(this.plugin, new Watch(item),
                    () -> this.watched.remove(id), FIRST_LOOK, INTERVAL);
            if (task == null) {
                this.watched.remove(id);
            }
        }
    }

    private final class Watch implements Consumer<ScheduledTask> {

        private final Item item;
        private Location last;

        private Watch(Item item) {
            this.item = item;
        }

        @Override
        public void accept(ScheduledTask task) {
            if (!enabled() || !ours(this.item) && !joinable(this.item)) {
                ItemStackService.this.watched.remove(this.item.getUniqueId());
                task.cancel();
                return;
            }
            int total = total(this.item);
            if (total != stored(this.item)) {
                set(this.item, total);
            }
            Location at = this.item.getLocation();
            // An item that did not move already looked around; a new one looks for it.
            if (this.last == null || this.last.distanceSquared(at) > 0.25) {
                this.last = at;
                joinNearby(this.item, at);
            }
        }
    }

    /** After a reload: writes the text again, or gives the item back to the game. */
    public void refresh(Item item) {
        if (ours(item)) {
            int total = total(item);
            if (enabled() || total > item.getItemStack().getMaxStackSize()) {
                set(item, total);
            } else {
                item.getPersistentDataContainer().remove(this.amountKey);
                item.customName(null);
                item.setCustomNameVisible(false);
            }
        }
        watch(item);
    }

    public boolean ours(Item item) {
        return stored(item) > 0;
    }

    /** @return whether the item stands for more than what the game sees in it */
    public boolean oversized(Item item, int seen) {
        return seen >= item.getItemStack().getMaxStackSize() && stored(item) > seen;
    }

    public int stored(Item item) {
        return item.getPersistentDataContainer().getOrDefault(this.amountKey, PersistentDataType.INTEGER, 0);
    }

    /** The game may have taken part of an item that fits in a pack; what it left is then what counts. */
    public int total(Item item) {
        int seen = item.getItemStack().getAmount();
        return oversized(item, seen) ? stored(item) : seen;
    }

    /** Changes the amount, removing the item when nothing is left. */
    public void set(Item item, int total) {
        if (total <= 0) {
            item.remove();
            return;
        }
        ItemStack stack = item.getItemStack().clone();
        stack.setAmount(Math.min(total, stack.getMaxStackSize()));
        item.setItemStack(stack);
        item.getPersistentDataContainer().set(this.amountKey, PersistentDataType.INTEGER, total);
        String hologram = this.stacks.get().items().hologram();
        item.customName(hologram.isEmpty() ? null : this.settings.get().messages().render(null, hologram,
                Placeholder.unparsed("quantidade", Integer.toString(total)),
                Placeholder.component("item", Compat.itemName(stack))));
        item.setCustomNameVisible(!hologram.isEmpty());
    }

    /** Whether the item is just lying there, rather than something another plugin shows or keeps for someone. */
    public boolean joinable(Item item) {
        if (item.isDead() || item.getPickupDelay() > LONGEST_DELAY || !item.canPlayerPickup() || item.getOwner() != null
                || !item.hasGravity() || item.isInvulnerable() || item.isUnlimitedLifetime()
                || item.isInsideVehicle() || !item.isEmpty()) {
            return false;
        }
        PersistentDataContainer data = item.getPersistentDataContainer();
        return ours(item) ? data.getKeys().size() == 1 : data.isEmpty() && item.customName() == null;
    }

    private void joinNearby(Item item, Location at) {
        StackSettings.Items options = this.stacks.get().items();
        double radius = options.radius();
        if (total(item) >= options.max() || !joinable(item) || !Bukkit.isOwnedByCurrentRegion(at, 1)) {
            return;
        }
        ItemStack stack = item.getItemStack();
        for (Entity near : at.getWorld().getNearbyEntities(at, radius, radius, radius,
                other -> other instanceof Item && !other.equals(item))) {
            Item target = (Item) near;
            if (ours(target) && target.getItemStack().isSimilar(stack) && joinable(target) && join(item, target)) {
                return;
            }
        }
    }

    /**
     * Passes what fits from an item to another of the same kind.
     *
     * @return whether nothing was left of the first
     */
    public boolean join(Item item, Item target) {
        int amount = total(item);
        int inTarget = total(target);
        int moved = Math.min(amount, this.stacks.get().items().max() - inTarget);
        if (moved <= 0) {
            return false;
        }
        set(target, inTarget + moved);
        target.setPickupDelay(Math.max(target.getPickupDelay(), item.getPickupDelay()));
        target.setTicksLived(Math.max(1, Math.min(target.getTicksLived(), item.getTicksLived())));
        set(item, amount - moved);
        return moved == amount;
    }

    /**
     * Puts as many as fit in the inventory.
     *
     * @return how many went in; what is left on the ground is up to the caller
     */
    public static int store(Inventory inventory, ItemStack kind, int total) {
        int pack = Math.min(kind.getMaxStackSize(), inventory.getMaxStackSize());
        long room = 0;
        for (ItemStack slot : inventory.getStorageContents()) {
            if (slot == null || slot.isEmpty()) {
                room += pack;
            } else if (slot.isSimilar(kind)) {
                room += Math.max(0, pack - slot.getAmount());
            }
        }
        int fits = (int) Math.min(total, room);
        int stored = 0;
        while (stored < fits) {
            int amount = Math.min(pack, fits - stored);
            ItemStack part = kind.clone();
            part.setAmount(amount);
            int refused = inventory.addItem(part).values().stream().mapToInt(ItemStack::getAmount).sum();
            stored += amount - refused;
            if (refused > 0) {
                break;
            }
        }
        return stored;
    }
}
