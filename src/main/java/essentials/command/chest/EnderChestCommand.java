package essentials.command.chest;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /echest}. */
public final class EnderChestCommand extends FeatureCommand {

    public EnderChestCommand(JavaPlugin plugin) {
        super(plugin, "echest");
    }

    @Override
    protected String description() {
        return Language.of("Abre o seu baú do fim", "Open your ender chest");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            player.openInventory(player.getEnderChest());
            config().messages().send(player, "aberto");
            return Command.SINGLE_SUCCESS;
        });
    }
}
