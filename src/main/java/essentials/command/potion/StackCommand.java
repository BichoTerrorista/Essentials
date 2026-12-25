package essentials.command.potion;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.message.MessageStyle;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /stack}: puts identical potions together. */
public final class StackCommand extends FeatureCommand {

    private volatile int limit = 64;

    public StackCommand(JavaPlugin plugin) {
        super(plugin, "potion", "stack");
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        // 99 is the highest stack size the game accepts.
        int loaded = Math.clamp(yaml.getInt("stack-limite"), 1, 99);
        return () -> this.limit = loaded;
    }

    @Override
    protected String description() {
        return Language.of("Junta as suas poções", "Stack your potions");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            boolean changed = stack(player);
            config().messages().send(player, changed ? "empilhado" : "nada");
            return changed ? Command.SINGLE_SUCCESS : 0;
        });
    }

    private boolean stack(Player player) {
        int max = this.limit;
        ItemStack[] contents = player.getInventory().getStorageContents();
        // Potions are the same when everything but the amount and the stack size matches.
        Map<ItemStack, List<Integer>> groups = new LinkedHashMap<>();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (item != null && isDrink(item.getType())) {
                groups.computeIfAbsent(withStackSize(item, null), key -> new ArrayList<>()).add(slot);
            }
        }

        boolean changed = false;
        for (var group : groups.entrySet()) {
            List<Integer> slots = group.getValue();
            int total = slots.stream().mapToInt(slot -> contents[slot].getAmount()).sum();
            // Only ever uses fewer slots than before, so nothing can fail to fit.
            if ((total + max - 1) / max >= slots.size()) {
                continue;
            }
            ItemStack model = withStackSize(group.getKey(), max);
            for (int slot : slots) {
                int amount = Math.min(total, max);
                contents[slot] = amount == 0 ? null : model.asQuantity(amount);
                total -= amount;
            }
            changed = true;
        }
        if (changed) {
            player.getInventory().setStorageContents(contents);
        }
        return changed;
    }

    private static ItemStack withStackSize(ItemStack item, Integer size) {
        ItemStack copy = item.asQuantity(1);
        ItemMeta meta = copy.getItemMeta();
        meta.setMaxStackSize(size);
        copy.setItemMeta(meta);
        return copy;
    }

    private static boolean isDrink(Material type) {
        return type == Material.POTION || type == Material.SPLASH_POTION || type == Material.LINGERING_POTION;
    }
}
