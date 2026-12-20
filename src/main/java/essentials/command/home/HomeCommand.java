package essentials.command.home;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.home.HomeService;
import essentials.location.StoredLocation;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /home <name>}; without a name it lists the homes. */
public final class HomeCommand extends FeatureCommand {

    private final HomeService homes;
    private final HomesCommand list;

    public HomeCommand(JavaPlugin plugin, HomeService homes, HomesCommand list) {
        super(plugin, "home", "home");
        this.homes = homes;
        this.list = list;
    }

    @Override
    protected String description() {
        return "Teleport to a home";
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            this.list.show(player);
            return Command.SINGLE_SUCCESS;
        }).then(Commands.argument("nome", StringArgumentType.word())
                .suggests((context, builder) -> suggest(context.getSource().getSender() instanceof Player player
                        ? this.homes.names(player.getUniqueId()) : List.of(), builder))
                .executes(context -> {
                    Player player = allowedPlayer(context.getSource());
                    return player == null ? 0 : go(player, StringArgumentType.getString(context, "nome"));
                }));
    }

    private int go(Player player, String name) {
        StoredLocation home = this.homes.find(player.getUniqueId(), name);
        TagResolver tag = Placeholder.unparsed("home", HomeService.normalize(name));
        if (home == null) {
            config().messages().send(player, "nao-encontrada", tag);
            return 0;
        }
        Optional<Location> target = home.toLocation();
        if (target.isEmpty()) {
            config().messages().send(player, "mundo-indisponivel", tag);
            return 0;
        }
        if (this.list.blocked(target.get().getWorld())) {
            config().messages().send(player, "mundo-bloqueado", tag);
            return 0;
        }
        player.getScheduler().run(this.plugin, task -> player.teleportAsync(target.get()), () -> { });
        config().messages().send(player, "teleportado", tag);
        return Command.SINGLE_SUCCESS;
    }
}
