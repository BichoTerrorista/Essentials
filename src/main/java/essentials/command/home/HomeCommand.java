package essentials.command.home;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.home.HomeService;
import essentials.location.StoredLocation;
import essentials.message.MessageStyle;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * {@code /home <name>}; without a name it lists the homes. {@code /home <player> <name>} goes to a public
 * home of someone else, and {@code /home publica|privada <name>} says who may use one.
 */
public final class HomeCommand extends FeatureCommand {

    private final HomeService homes;
    private final HomesCommand list;
    private final VisibilityCommand open;
    private final VisibilityCommand close;
    private volatile String openWord = "";
    private volatile String closeWord = "";

    public HomeCommand(JavaPlugin plugin, HomeService homes, HomesCommand list,
            VisibilityCommand open, VisibilityCommand close) {
        super(plugin, "home", "home");
        this.homes = homes;
        this.list = list;
        this.open = open;
        this.close = close;
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        String opening = yaml.getString("home.subcomando-publica", "").trim();
        String closing = yaml.getString("home.subcomando-privada", "").trim();
        return () -> {
            this.openWord = opening;
            this.closeWord = closing;
        };
    }

    @Override
    protected String description() {
        return Language.of("Vai até uma home", "Teleport to a home");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            this.list.show(player, 1);
            return Command.SINGLE_SUCCESS;
        }).then(Commands.argument(Language.argument("nome"), StringArgumentType.word())
                .suggests((context, builder) -> suggest(context.getSource().getSender() instanceof Player player
                        ? this.homes.names(player.getUniqueId()) : List.of(), builder))
                .executes(context -> {
                    Player player = allowedPlayer(context.getSource());
                    return player == null ? 0 : go(player, StringArgumentType.getString(context, Language.argument("nome")));
                })
                .then(Commands.argument(Language.argument("home"), StringArgumentType.word())
                        .suggests((context, builder) -> suggest(this.homes.knownPublicNames(
                                StringArgumentType.getString(context, Language.argument("nome"))), builder))
                        .executes(context -> {
                            Player player = allowedPlayer(context.getSource());
                            return player == null ? 0 : visit(player, StringArgumentType.getString(context, Language.argument("nome")),
                                    StringArgumentType.getString(context, Language.argument("home")));
                        })));
        subcommand(root, this.openWord, this.open);
        subcommand(root, this.closeWord, this.close);
    }

    private void subcommand(LiteralArgumentBuilder<CommandSourceStack> root, String word, VisibilityCommand command) {
        if (word.isEmpty() || word.contains(" ")) {
            return;
        }
        root.then(Commands.literal(word)
                .requires(source -> command.config().enabled())
                .executes(context -> {
                    // A home may have this name.
                    if (context.getSource().getExecutor() instanceof Player player
                            && this.homes.find(player.getUniqueId(), word) != null) {
                        return allowedPlayer(context.getSource()) == null ? 0 : go(player, word);
                    }
                    return command.usage(context.getSource(), config().name() + " " + word);
                })
                .then(command.name()));
    }

    private int go(Player player, String name) {
        StoredLocation home = this.homes.find(player.getUniqueId(), name);
        TagResolver tag = Placeholder.unparsed("home", HomeService.normalize(name));
        if (home == null) {
            config().messages().send(player, "nao-encontrada", tag);
            return 0;
        }
        return teleport(player, home, "teleportado", tag);
    }

    private int visit(Player player, String ownerName, String name) {
        if (ownerName.equalsIgnoreCase(player.getName())) {
            return go(player, name);
        }
        this.homes.findOwner(ownerName).whenComplete((owner, failure) -> {
            if (failure != null) {
                this.plugin.getSLF4JLogger().error(Language.of("Não foi possível ler as homes de {}.",
                    "Could not read the homes of {}."), ownerName, failure);
            }
            player.getScheduler().run(this.plugin, task -> arrive(player, owner, ownerName, name), null);
        });
        return Command.SINGLE_SUCCESS;
    }

    private void arrive(Player player, UUID owner, String ownerName, String name) {
        TagResolver tag = TagResolver.resolver(
                Placeholder.unparsed("home", HomeService.normalize(name)),
                Placeholder.unparsed("jogador", ownerName));
        StoredLocation home = owner == null || !this.homes.isPublic(owner, name) ? null : this.homes.find(owner, name);
        if (home == null) {
            // The same answer for a private home, so that nobody finds out about it.
            config().messages().send(player, "publica-nao-encontrada", tag);
            return;
        }
        teleport(player, home, "visitada", tag);
    }

    private int teleport(Player player, StoredLocation home, String message, TagResolver tag) {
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
        config().messages().send(player, message, tag);
        return Command.SINGLE_SUCCESS;
    }
}
