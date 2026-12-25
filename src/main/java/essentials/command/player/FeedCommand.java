package essentials.command.player;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /feed}. */
public final class FeedCommand extends FeatureCommand {

    public FeedCommand(JavaPlugin plugin) {
        super(plugin, "feed");
    }

    @Override
    protected String description() {
        return Language.of("Enche a sua barra de fome", "Fill your food bar");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            player.setFoodLevel(20);
            player.setSaturation(20);
            player.setExhaustion(0);
            config().messages().send(player, "alimentado");
            return Command.SINGLE_SUCCESS;
        });
    }
}
