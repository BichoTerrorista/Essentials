package essentials.command.spawn;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.spawn.SpawnService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Optional;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /spawn}. */
public final class SpawnCommand extends FeatureCommand {

    private final SpawnService spawn;

    public SpawnCommand(JavaPlugin plugin, SpawnService spawn) {
        super(plugin, "spawn");
        this.spawn = spawn;
    }

    @Override
    protected String description() {
        return "Teleport to the spawn";
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            Optional<Location> target = this.spawn.location();
            if (target.isEmpty()) {
                config().messages().send(player, "spawn-nao-definido");
                return 0;
            }
            player.getScheduler().run(this.plugin, task -> player.teleportAsync(target.get()), () -> { });
            config().messages().send(player, "teleportado");
            return Command.SINGLE_SUCCESS;
        });
    }
}
