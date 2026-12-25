package essentials.command.back;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.back.BackService;
import essentials.command.FeatureCommand;
import essentials.config.GeneralSettings;
import essentials.config.Language;
import essentials.config.RuleSettings;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Optional;
import java.util.function.Supplier;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /back}. */
public final class BackCommand extends FeatureCommand {

    private final BackService back;
    private final Supplier<GeneralSettings> settings;

    public BackCommand(JavaPlugin plugin, BackService back, Supplier<GeneralSettings> settings) {
        super(plugin, "back");
        this.back = back;
        this.settings = settings;
    }

    @Override
    protected String description() {
        return Language.of("Volta para o seu último local", "Return to your last location");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            Optional<Location> target = this.back.last(player);
            if (target.isEmpty()) {
                config().messages().send(player, "nenhum-local");
                return 0;
            }
            if (RuleSettings.listed(this.settings.get().rules().backBlockedWorlds(),
                    target.get().getWorld().getName())) {
                config().messages().send(player, "mundo-bloqueado");
                return 0;
            }
            player.getScheduler().run(this.plugin,
                    task -> player.teleportAsync(target.get()), () -> { });
            config().messages().send(player, "voltou");
            return Command.SINGLE_SUCCESS;
        });
    }
}
