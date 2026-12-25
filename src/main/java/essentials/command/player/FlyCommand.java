package essentials.command.player;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.function.Predicate;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /fly}. */
public final class FlyCommand extends FeatureCommand {

    private final Predicate<Player> forbidden;

    public FlyCommand(JavaPlugin plugin, Predicate<Player> forbidden) {
        super(plugin, "fly");
        this.forbidden = forbidden;
    }

    /** Told to a player whose flight was refused or taken away. */
    public void refuse(Player player) {
        config().messages().send(player, "proibido");
    }

    @Override
    protected String description() {
        return Language.of("Liga ou desliga o voo", "Toggle flight");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
                config().messages().send(player, "modo-ja-voa");
                return 0;
            }
            boolean on = !player.getAllowFlight();
            if (on && this.forbidden.test(player)) {
                refuse(player);
                return 0;
            }
            player.setAllowFlight(on);
            if (!on) {
                player.setFlying(false);
            }
            config().messages().send(player, on ? "ativado" : "desativado");
            return Command.SINGLE_SUCCESS;
        });
    }
}
