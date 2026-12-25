package essentials.command.anvil;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.compat.Compat;
import essentials.config.Language;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /bigorna}: the game's own anvil without the block, so anvil rules apply to it too. */
public final class AnvilCommand extends FeatureCommand {

    public AnvilCommand(JavaPlugin plugin) {
        super(plugin, "bigorna");
    }

    @Override
    protected String description() {
        return Language.of("Abre uma bigorna portátil", "Open a portable anvil");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            Compat.menus().anvil(player);
            config().messages().send(player, "aberta");
            return Command.SINGLE_SUCCESS;
        });
    }
}