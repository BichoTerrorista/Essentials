package essentials.command.admin;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /worldborderset <world> <size> <x> <z> <seconds>}. */
public final class WorldBorderCommand extends FeatureCommand {

    /** What the game accepts for the size and for the center. */
    private static final double MAX_SIZE = 59_999_968;
    private static final double MAX_CENTER = 29_999_984;

    public WorldBorderCommand(JavaPlugin plugin) {
        super(plugin, "worldborderset");
    }

    @Override
    protected String description() {
        return Language.of("Define a borda de um mundo", "Set the border of a world");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        RequiredArgumentBuilder<CommandSourceStack, Integer> seconds = Commands
                .argument(Language.argument("seconds"), IntegerArgumentType.integer(0, 10_000_000))
                .executes(this::apply);
        RequiredArgumentBuilder<CommandSourceStack, Double> z = Commands
                .argument(Language.argument("z"), DoubleArgumentType.doubleArg(-MAX_CENTER, MAX_CENTER))
                .executes(this::usage).then(seconds);
        RequiredArgumentBuilder<CommandSourceStack, Double> x = Commands
                .argument(Language.argument("x"), DoubleArgumentType.doubleArg(-MAX_CENTER, MAX_CENTER))
                .executes(this::usage).then(z);
        RequiredArgumentBuilder<CommandSourceStack, Double> size = Commands
                .argument(Language.argument("size"), DoubleArgumentType.doubleArg(1, MAX_SIZE))
                .executes(this::usage).then(x);
        RequiredArgumentBuilder<CommandSourceStack, String> world = Commands
                .argument(Language.argument("world"), StringArgumentType.word())
                .suggests((context, builder) ->
                        suggest(Bukkit.getWorlds().stream().map(World::getName).toList(), builder))
                .executes(this::usage).then(size);
        root.executes(this::usage).then(world);
    }

    private int usage(CommandContext<CommandSourceStack> context) {
        CommandSender sender = context.getSource().getSender();
        CommandConfig current = config();
        String key = CommandConfig.allowed(sender, current.usePermission()) ? "uso" : "sem-permissao";
        current.messages().send(sender, key, Placeholder.unparsed("comando", current.name()));
        return 0;
    }

    private int apply(CommandContext<CommandSourceStack> context) {
        CommandSender sender = context.getSource().getSender();
        CommandConfig current = config();
        if (!CommandConfig.allowed(sender, current.usePermission())) {
            current.messages().send(sender, "sem-permissao");
            return 0;
        }
        String name = StringArgumentType.getString(context, Language.argument("world"));
        World world = Bukkit.getWorld(name);
        if (world == null) {
            current.messages().send(sender, "mundo-nao-encontrado", Placeholder.unparsed("mundo", name));
            return 0;
        }
        double size = DoubleArgumentType.getDouble(context, Language.argument("size"));
        double x = DoubleArgumentType.getDouble(context, Language.argument("x"));
        double z = DoubleArgumentType.getDouble(context, Language.argument("z"));
        int seconds = IntegerArgumentType.getInteger(context, Language.argument("seconds"));
        // World borders belong to the global region.
        Bukkit.getGlobalRegionScheduler().execute(this.plugin, () -> {
            WorldBorder border = world.getWorldBorder();
            border.setCenter(x, z);
            if (seconds == 0) {
                border.setSize(size);
            } else {
                border.setSize(size, TimeUnit.SECONDS, seconds);
            }
        });
        current.messages().send(sender, "definida",
                Placeholder.unparsed("mundo", world.getName()),
                Placeholder.unparsed("tamanho", number(size)),
                Placeholder.unparsed("x", number(x)),
                Placeholder.unparsed("z", number(z)),
                Placeholder.unparsed("tempo", Integer.toString(seconds)));
        return Command.SINGLE_SUCCESS;
    }

    /** "500" rather than "500.0". */
    private static String number(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
}