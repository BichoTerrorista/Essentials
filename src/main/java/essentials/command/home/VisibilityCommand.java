package essentials.command.home;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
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

/** {@code /publica <name>} and {@code /privar <name>}; also used by {@code /home publica|privada <name>}. */
public final class VisibilityCommand extends FeatureCommand {

    private final HomeService homes;
    private final boolean open;

    private VisibilityCommand(JavaPlugin plugin, HomeService homes, String section, boolean open) {
        super(plugin, "home", section);
        this.homes = homes;
        this.open = open;
    }

    public static VisibilityCommand open(JavaPlugin plugin, HomeService homes) {
        return new VisibilityCommand(plugin, homes, "publica", true);
    }

    public static VisibilityCommand close(JavaPlugin plugin, HomeService homes) {
        return new VisibilityCommand(plugin, homes, "privar", false);
    }

    @Override
    protected String description() {
        return this.open ? Language.of("Deixa todos usarem uma home", "Let everyone use a home") : Language.of("Deixa uma home só para você", "Keep a home to yourself");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> usage(context.getSource(), config().name())).then(name());
    }

    int usage(CommandSourceStack source, String typed) {
        Player player = allowedPlayer(source);
        if (player != null) {
            config().messages().send(player, "uso", Placeholder.unparsed("comando", typed));
        }
        return 0;
    }

    /** The argument with the home, suggesting only those the command would change. */
    RequiredArgumentBuilder<CommandSourceStack, String> name() {
        return Commands.argument(Language.argument("nome"), StringArgumentType.word())
                .suggests((context, builder) -> suggest(context.getSource().getSender() instanceof Player player
                        ? this.homes.names(player.getUniqueId()).stream()
                                .filter(name -> this.homes.isPublic(player.getUniqueId(), name) != this.open).toList()
                        : List.of(), builder))
                .executes(context -> {
                    Player player = allowedPlayer(context.getSource());
                    return player == null ? 0 : change(player, StringArgumentType.getString(context, Language.argument("nome")));
                });
    }

    private int change(Player player, String name) {
        TagResolver tag = TagResolver.resolver(
                Placeholder.unparsed("home", HomeService.normalize(name)),
                Placeholder.unparsed("jogador", player.getName()));
        if (this.homes.find(player.getUniqueId(), name) == null) {
            config().messages().send(player, "nao-encontrada", tag);
            return 0;
        }
        if (this.homes.isPublic(player.getUniqueId(), name) == this.open) {
            config().messages().send(player, "ja-esta", tag);
            return 0;
        }
        this.homes.setPublic(player.getUniqueId(), name, this.open ? player.getName() : null);
        config().messages().send(player, "alterada", tag);
        return Command.SINGLE_SUCCESS;
    }
}
