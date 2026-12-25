package essentials.command.player;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.compat.Compat;
import essentials.config.Language;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /heal}. */
public final class HealCommand extends FeatureCommand {

    public HealCommand(JavaPlugin plugin) {
        super(plugin, "heal");
    }

    @Override
    protected String description() {
        return Language.of("Recupera a sua vida", "Restore your health");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null || player.isDead()) {
                return 0;
            }
            player.setHealth(Compat.maxHealth(player));
            player.setFireTicks(0);
            player.setRemainingAir(player.getMaximumAir());
            config().messages().send(player, "curado");
            return Command.SINGLE_SUCCESS;
        });
    }
}