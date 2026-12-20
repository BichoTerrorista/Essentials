package essentials.inventory;

import java.util.EnumMap;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/**
 * Shared by the commands that turn items into other items. Only plain items count: renamed,
 * enchanted or otherwise changed ones are never consumed.
 */
public final class Inventories {

    private Inventories() {
    }

    public static Map<Material, Integer> countPlain(PlayerInventory inventory) {
        Map<Material, Integer> counts = new EnumMap<>(Material.class);
        for (ItemStack item : inventory.getStorageContents()) {
            if (plain(item)) {
                counts.merge(item.getType(), item.getAmount(), Integer::sum);
            }
        }
        return counts;
    }

    public static void removePlain(PlayerInventory inventory, Map<Material, Integer> amounts) {
        Map<Material, Integer> left = new EnumMap<>(Material.class);
        left.putAll(amounts);
        ItemStack[] contents = inventory.getStorageContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (!plain(item)) {
                continue;
            }
            int taken = Math.min(item.getAmount(), left.getOrDefault(item.getType(), 0));
            if (taken > 0) {
                left.merge(item.getType(), -taken, Integer::sum);
                item.setAmount(item.getAmount() - taken);
                contents[slot] = item.getAmount() == 0 ? null : item;
            }
        }
        inventory.setStorageContents(contents);
    }

    /** Gives {@code total} items like the model. What does not fit is dropped instead of being lost. */
    public static void give(Player player, ItemStack model, int total) {
        int max = Math.max(1, model.getMaxStackSize());
        for (int left = total; left > 0; left -= max) {
            ItemStack stack = model.clone();
            stack.setAmount(Math.min(left, max));
            player.getInventory().addItem(stack).values()
                    .forEach(rest -> player.getWorld().dropItem(player.getLocation(), rest,
                            dropped -> dropped.setOwner(player.getUniqueId())));
        }
    }

    private static boolean plain(ItemStack item) {
        return item != null && !item.isEmpty() && item.isSimilar(ItemStack.of(item.getType()));
    }
}
