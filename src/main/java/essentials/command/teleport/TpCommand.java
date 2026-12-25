package essentials.command.teleport;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /tp <player> [destination]} and {@code /tp [player] <x> <y> <z>}. Nobody is sent to themselves. */
public final class TpCommand extends FeatureCommand {

    private static final double LIMIT = 30_000_000;

    public TpCommand(JavaPlugin plugin) {
        super(plugin, "teleporte", "tp");
    }

    @Override
    protected String description() {
        return Language.of("Vai até um jogador", "Teleport to a player");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            CommandSender sender = context.getSource().getSender();
            CommandConfig config = config();
            String key = CommandConfig.allowed(sender, config.usePermission()) ? "uso" : "sem-permissao";
            config.messages().send(sender, key, Placeholder.unparsed("comando", config.name()));
            return 0;
        });

        // Coordinates are added first: Brigadier keeps the first branch when two read the whole input,
        // and "100 64 100" also reads as player names.
        root.then(coordinatesThen(this::toPosition));
        root.then(Commands.argument(Language.argument("player"), StringArgumentType.word())
                .suggests((context, builder) -> suggestPlayers(context, builder))
                .executes(this::toPlayer)
                .then(coordinatesThen(this::moveOtherTo))
                .then(Commands.argument(Language.argument("destination"), StringArgumentType.word())
                        .suggests((context, builder) -> suggestPlayers(context, builder))
                        .executes(this::moveOther)));
    }

    /** The {@code <x> <y> <z>} arguments, ending in the given action. */
    private static RequiredArgumentBuilder<CommandSourceStack, Double> coordinatesThen(
            Command<CommandSourceStack> action) {
        return Commands.argument(Language.argument("x"), DoubleArgumentType.doubleArg(-LIMIT, LIMIT))
                .then(Commands.argument(Language.argument("y"), DoubleArgumentType.doubleArg(-LIMIT, LIMIT))
                        .then(Commands.argument(Language.argument("z"), DoubleArgumentType.doubleArg(-LIMIT, LIMIT))
                                .executes(action)));
    }

    private int toPlayer(CommandContext<CommandSourceStack> context) {
        Player player = allowedPlayer(context.getSource());
        if (player == null) {
            return 0;
        }
        Player target = online(context, Language.argument("player"));
        if (target == null) {
            return 0;
        }
        if (target.equals(player)) {
            config().messages().send(player, "voce-mesmo");
            return 0;
        }
        teleport(player, target.getLocation());
        config().messages().send(player, "teleportado", Placeholder.unparsed("player", target.getName()));
        return Command.SINGLE_SUCCESS;
    }

    /** Also works from the console. */
    private int moveOther(CommandContext<CommandSourceStack> context) {
        CommandSender sender = context.getSource().getSender();
        CommandConfig config = config();
        if (!mayMoveOthers(sender)) {
            return 0;
        }
        Player moved = online(context, Language.argument("player"));
        Player destination = moved == null ? null : online(context, Language.argument("destination"));
        if (destination == null) {
            return 0;
        }
        if (moved.equals(destination)) {
            config.messages().send(sender, "voce-mesmo");
            return 0;
        }
        teleport(moved, destination.getLocation());
        config.messages().send(sender, "teleportado-outro",
                Placeholder.unparsed("player", moved.getName()),
                Placeholder.unparsed("destino", destination.getName()));
        return Command.SINGLE_SUCCESS;
    }

    private int toPosition(CommandContext<CommandSourceStack> context) {
        Player player = allowedPlayer(context.getSource());
        if (player == null) {
            return 0;
        }
        Location target = position(context, player);
        teleport(player, target);
        config().messages().send(player, "teleportado-coordenadas", coordinates(target));
        return Command.SINGLE_SUCCESS;
    }

    /** Also works from the console, where the coordinates are in the world of the moved player. */
    private int moveOtherTo(CommandContext<CommandSourceStack> context) {
        CommandSender sender = context.getSource().getSender();
        if (!mayMoveOthers(sender)) {
            return 0;
        }
        Player moved = online(context, Language.argument("player"));
        if (moved == null) {
            return 0;
        }
        Location target = position(context, moved);
        teleport(moved, target);
        config().messages().send(sender, "teleportado-outro-coordenadas",
                TagResolver.resolver(coordinates(target), Placeholder.unparsed("player", moved.getName())));
        return Command.SINGLE_SUCCESS;
    }

    private boolean mayMoveOthers(CommandSender sender) {
        CommandConfig config = config();
        boolean allowed = CommandConfig.allowed(sender, config.usePermission())
                && CommandConfig.allowed(sender, config.othersPermission());
        if (!allowed) {
            config.messages().send(sender, "sem-permissao");
        }
        return allowed;
    }

    /** @return the typed coordinates in the world of the moved player */
    private static Location position(CommandContext<CommandSourceStack> context, Player moved) {
        Location current = moved.getLocation();
        return new Location(current.getWorld(),
                centered(DoubleArgumentType.getDouble(context, Language.argument("x"))),
                DoubleArgumentType.getDouble(context, Language.argument("y")),
                centered(DoubleArgumentType.getDouble(context, Language.argument("z"))),
                current.getYaw(), current.getPitch());
    }

    /** Whole numbers mean the middle of the block, as in the game's command. */
    private static double centered(double value) {
        return value == Math.floor(value) ? value + 0.5 : value;
    }

    private static TagResolver coordinates(Location location) {
        return TagResolver.resolver(
                Placeholder.unparsed("x", Integer.toString(location.getBlockX())),
                Placeholder.unparsed("y", Integer.toString(location.getBlockY())),
                Placeholder.unparsed("z", Integer.toString(location.getBlockZ())));
    }

    /** @return the online player named in the argument, or {@code null} after telling the sender */
    private Player online(CommandContext<CommandSourceStack> context, String argument) {
        String name = StringArgumentType.getString(context, argument);
        Player found = visiblePlayer(context.getSource().getSender(), name);
        if (found == null) {
            config().messages().send(context.getSource().getSender(), "jogador-offline",
                    Placeholder.unparsed("player", name));
        }
        return found;
    }

    private void teleport(Player moved, Location target) {
        moved.getScheduler().run(this.plugin, task -> moved.teleportAsync(target), () -> { });
    }
}
