package essentials.command.menu;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.compat.Compat;
import essentials.config.Language;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /workbench}. */
public final class WorkbenchCommand extends FeatureCommand {

    public WorkbenchCommand(JavaPlugin plugin) {
        super(plugin, "workbench");
    }

    @Override
    protected String description() {
        return Language.of("Abre uma bancada portátil", "Open a portable crafting table");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            Compat.menus().crafting(player);
            config().messages().send(player, "aberta");
            return Command.SINGLE_SUCCESS;
        });
    }
}