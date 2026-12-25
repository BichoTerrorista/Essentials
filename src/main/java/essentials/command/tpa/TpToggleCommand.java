package essentials.command.tpa;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.storage.PlayerPrefs;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /tptoggle}: stops or resumes receiving requests. The choice stays in the database. */
public final class TpToggleCommand extends FeatureCommand {

    private static final String CHOICE = "tpa_desativado";

    private final PlayerPrefs prefs;

    public TpToggleCommand(JavaPlugin plugin, PlayerPrefs prefs) {
        super(plugin, "tpa", "tptoggle");
        this.prefs = prefs;
    }

    boolean blocks(Player player) {
        return this.prefs.is(player, CHOICE);
    }

    @Override
    protected String description() {
        return Language.of("Para ou volta a receber pedidos de teleporte", "Stop or resume receiving teleport requests");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            if (blocks(player)) {
                this.prefs.clear(player.getUniqueId(), CHOICE);
                config().messages().send(player, "ativado");
            } else {
                this.prefs.set(player.getUniqueId(), CHOICE, true);
                config().messages().send(player, "desativado");
            }
            return Command.SINGLE_SUCCESS;
        });
    }
}
