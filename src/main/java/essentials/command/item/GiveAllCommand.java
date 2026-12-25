package essentials.command.item;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.inventory.Inventories;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /giveall}: everyone else receives a copy of the item in hand. */
public final class GiveAllCommand extends FeatureCommand {

    public GiveAllCommand(JavaPlugin plugin) {
        super(plugin, "giveall");
    }

    @Override
    protected String description() {
        return Language.of("Dá o item da sua mão para todos", "Give the item in your hand to everyone");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player sender = allowedPlayer(context.getSource());
            if (sender == null) {
                return 0;
            }
            ItemStack item = sender.getInventory().getItemInMainHand().clone();
            if (item.isEmpty()) {
                config().messages().send(sender, "sem-item");
                return 0;
            }
            if (Bukkit.getOnlinePlayers().size() < 2) {
                config().messages().send(sender, "sem-jogadores");
                return 0;
            }
            TagResolver details = TagResolver.resolver(
                    Placeholder.unparsed("player", sender.getName()),
                    Placeholder.unparsed("quantidade", Integer.toString(item.getAmount())),
                    Placeholder.component("item", item.displayName()));
            for (Player target : Bukkit.getOnlinePlayers()) {
                target.getScheduler().run(this.plugin, task -> {
                    if (!target.equals(sender)) {
                        Inventories.give(target, item, item.getAmount());
                    }
                    config().messages().send(target, "anuncio", details);
                }, () -> { });
            }
            return Command.SINGLE_SUCCESS;
        });
    }
}
