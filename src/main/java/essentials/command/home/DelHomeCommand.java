package essentials.command.home;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.home.HomeService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /delhome <name>}. */
public final class DelHomeCommand extends FeatureCommand {

    private final HomeService homes;

    public DelHomeCommand(JavaPlugin plugin, HomeService homes) {
        super(plugin, "home", "delhome");
        this.homes = homes;
    }

    @Override
    protected String description() {
        return Language.of("Apaga uma home", "Delete a home");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player != null) {
                config().messages().send(player, "uso", Placeholder.unparsed("comando", config().name()));
            }
            return 0;
        }).then(Commands.argument(Language.argument("nome"), StringArgumentType.word())
                .suggests((context, builder) -> suggest(context.getSource().getSender() instanceof Player player
                        ? this.homes.names(player.getUniqueId()) : List.of(), builder))
                .executes(context -> {
                    Player player = allowedPlayer(context.getSource());
                    if (player == null) {
                        return 0;
                    }
                    String name = StringArgumentType.getString(context, Language.argument("nome"));
                    TagResolver tag = Placeholder.unparsed("home", HomeService.normalize(name));
                    if (!this.homes.remove(player.getUniqueId(), name)) {
                        config().messages().send(player, "nao-encontrada", tag);
                        return 0;
                    }
                    config().messages().send(player, "deletada", tag);
                    return Command.SINGLE_SUCCESS;
                }));
    }
}
