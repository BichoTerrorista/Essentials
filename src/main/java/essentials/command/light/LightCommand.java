package essentials.command.light;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.light.LightService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /luz}: turns the night vision on and off. */
public final class LightCommand extends FeatureCommand {

    private final LightService light;

    public LightCommand(JavaPlugin plugin, LightService light) {
        super(plugin, "luz");
        this.light = light;
    }

    @Override
    protected String description() {
        return Language.of("Liga ou desliga a visão noturna", "Toggle night vision");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            player.getScheduler().run(this.plugin, task -> {
                String key = this.light.toggle(player) ? "ativada" : "desativada";
                config().messages().send(player, key);
            }, () -> { });
            return Command.SINGLE_SUCCESS;
        });
    }
}
