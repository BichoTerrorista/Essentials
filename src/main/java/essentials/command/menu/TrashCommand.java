package essentials.command.menu;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /trash}: a throwaway inventory; nothing keeps it, so closing it destroys the content. */
public final class TrashCommand extends FeatureCommand {

    public TrashCommand(JavaPlugin plugin) {
        super(plugin, "trash");
    }

    @Override
    protected String description() {
        return Language.of("Abre uma lixeira", "Open a trash can");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            player.openInventory(Bukkit.createInventory(null, 36, config().messages().component(player, "titulo")));
            return Command.SINGLE_SUCCESS;
        });
    }
}
