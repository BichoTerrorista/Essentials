package essentials.command.hat;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Set;
import java.util.function.Supplier;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /hat}: wears the item in the main hand on the head. */
public final class HatCommand extends FeatureCommand {

    /** "hat-itens-bloqueados" of config.yml. */
    private final Supplier<Set<Material>> blocked;

    public HatCommand(JavaPlugin plugin, Supplier<Set<Material>> blocked) {
        super(plugin, "hat");
        this.blocked = blocked;
    }

    @Override
    protected String description() {
        return Language.of("Coloca o item da mão na cabeça", "Wear the item in your hand");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            player.getScheduler().run(this.plugin,
                    task -> config().messages().send(player, wear(player)), () -> { });
            return Command.SINGLE_SUCCESS;
        });
    }

    /** @return the key of the message that says what happened */
    private String wear(Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack hand = inventory.getItemInMainHand();
        if (hand.isEmpty()) {
            return "mao-vazia";
        }
        if (this.blocked.get().contains(hand.getType())) {
            return "item-bloqueado";
        }
        ItemStack helmet = inventory.getHelmet();
        boolean wearing = helmet != null && !helmet.isEmpty();
        if (wearing && helmet.containsEnchantment(Enchantment.BINDING_CURSE)
                && player.getGameMode() != GameMode.CREATIVE) {
            return "capacete-preso";
        }

        if (hand.getAmount() == 1) {
            inventory.setHelmet(hand.clone());
            inventory.setItemInMainHand(wearing ? helmet.clone() : null);
        } else {
            // Only one item of the stack goes to the head.
            ItemStack old = wearing ? helmet.clone() : null;
            ItemStack one = hand.asOne();
            hand.setAmount(hand.getAmount() - 1);
            inventory.setItemInMainHand(hand);
            inventory.setHelmet(one);
            if (old != null) {
                inventory.addItem(old).values()
                        .forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
            }
        }
        return "equipado";
    }
}
