package essentials.command.spawn;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.spawn.SpawnService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /setspawn}: the spawn becomes where the player is standing and looking. */
public final class SetSpawnCommand extends FeatureCommand {

    private final SpawnService spawn;

    public SetSpawnCommand(JavaPlugin plugin, SpawnService spawn) {
        super(plugin, "setspawn");
        this.spawn = spawn;
    }

    @Override
    protected String description() {
        return "Set the spawn";
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            this.spawn.set(player.getLocation());
            config().messages().send(player, "spawn-definido");
            return Command.SINGLE_SUCCESS;
        });
    }
}
