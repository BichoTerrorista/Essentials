package essentials.stack;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.inventory.ItemStack;

/** Repeats the drops of one mob for several mobs, packing them into full item stacks. */
public final class DropMultiplier {

    private DropMultiplier() {
    }

    public static List<ItemStack> multiply(List<ItemStack> drops, int times) {
        List<ItemStack> templates = new ArrayList<>();
        List<Long> totals = new ArrayList<>();
        for (ItemStack drop : drops) {
            if (drop == null || drop.getType().isAir() || drop.getAmount() <= 0) {
                continue;
            }
            long amount = (long) drop.getAmount() * times;
            int index = indexOfSimilar(templates, drop);
            if (index >= 0) {
                totals.set(index, totals.get(index) + amount);
            } else {
                templates.add(drop);
                totals.add(amount);
            }
        }

        List<ItemStack> result = new ArrayList<>();
        for (int i = 0; i < templates.size(); i++) {
            ItemStack template = templates.get(i);
            long left = totals.get(i);
            int max = Math.max(1, template.getMaxStackSize());
            while (left > 0) {
                ItemStack part = template.clone();
                part.setAmount((int) Math.min(max, left));
                result.add(part);
                left -= part.getAmount();
            }
        }
        return result;
    }

    private static int indexOfSimilar(List<ItemStack> templates, ItemStack drop) {
        for (int i = 0; i < templates.size(); i++) {
            if (templates.get(i).isSimilar(drop)) {
                return i;
            }
        }
        return -1;
    }
}
