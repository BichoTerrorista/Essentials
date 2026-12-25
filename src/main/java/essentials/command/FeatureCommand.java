package essentials.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import essentials.config.YamlFiles;
import essentials.message.MessageStyle;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Collection;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.UnaryOperator;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Base of every command configured by a file in "comandos". A file holds one command, or several
 * related ones in sections. To add a command: extend this class, ship its YAML in
 * {@code resources/comandos} and list it in the main class.
 */
public abstract class FeatureCommand {

    protected final JavaPlugin plugin;
    private final String file;
    private final String path;
    private volatile CommandConfig config;

    /** A command that has the whole file to itself. */
    protected FeatureCommand(JavaPlugin plugin, String file) {
        this(plugin, file, "");
    }

    /** A command that shares the file with others, inside {@code section}. */
    protected FeatureCommand(JavaPlugin plugin, String file, String section) {
        this.plugin = plugin;
        this.file = file;
        this.path = section.isEmpty() ? "" : section + ".";
    }

    /**
     * Reads the YAML file without changing anything yet, so that a broken file never leaves
     * the plugin half reloaded.
     *
     * @return the action that puts the new values in use
     */
    public final Runnable prepare(MessageStyle style) {
        YamlConfiguration yaml = YamlFiles.load(this.plugin, "comandos/" + this.file + ".yml");
        CommandConfig loaded = CommandConfig.from(
                this.file, this.path, yaml, style, this.plugin.getSLF4JLogger());
        Runnable extra = prepareExtra(yaml, style);
        return () -> {
            extra.run();
            this.config = loaded;
        };
    }

    /** Hook for the keys only this command has. Same contract as {@link #prepare(MessageStyle)}. */
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        return () -> { };
    }

    public final CommandConfig config() {
        return Objects.requireNonNull(this.config, "prepare() was not applied");
    }

    /**
     * Registers the command under the configured names, unless it is disabled.
     *
     * @param bare wraps what the command does when typed without arguments
     */
    public final void register(Commands registrar, UnaryOperator<Command<CommandSourceStack>> bare) {
        CommandConfig current = config();
        if (!current.enabled()) {
            return;
        }
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(current.name())
                // Disabling on reload hides the command right away.
                .requires(source -> config().enabled());
        build(root);
        if (root.getCommand() != null) {
            root.executes(bare.apply(root.getCommand()));
        }
        registrar.register(root.build(), description(), current.aliases());
    }

    /**
     * Gate of the commands a player runs on themselves. Sends the reason when it fails.
     *
     * @return the player, or {@code null} when the command must not run
     */
    protected final Player allowedPlayer(CommandSourceStack source) {
        CommandSender sender = source.getSender();
        CommandConfig current = config();
        if (!CommandConfig.allowed(sender, current.usePermission())) {
            current.messages().send(sender, "sem-permissao");
            return null;
        }
        if (!(source.getExecutor() instanceof Player player)) {
            current.messages().send(sender, "apenas-jogadores");
            return null;
        }
        return player;
    }

    /** Reads a section that works like a command of its own, such as a subcommand. */
    protected final CommandConfig section(YamlConfiguration yaml, String section, MessageStyle style) {
        return CommandConfig.from(this.file, section + ".", yaml, style, this.plugin.getSLF4JLogger());
    }

    protected static CompletableFuture<Suggestions> suggest(Collection<String> options, SuggestionsBuilder builder) {
        String remaining = builder.getRemainingLowerCase();
        options.stream()
                .filter(option -> option.toLowerCase(Locale.ROOT).startsWith(remaining))
                .forEach(builder::suggest);
        return builder.buildFuture();
    }

    protected static CompletableFuture<Suggestions> suggestPlayers(
            CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        CommandSender viewer = context.getSource().getSender();
        return suggest(Bukkit.getOnlinePlayers().stream()
                .filter(player -> visible(viewer, player))
                .map(Player::getName)
                .toList(), builder);
    }

    /** @return the online player with that name, or {@code null} when offline or hidden from the viewer */
    protected static Player visiblePlayer(CommandSender viewer, String name) {
        Player found = Bukkit.getPlayerExact(name);
        return found != null && visible(viewer, found) ? found : null;
    }

    private static boolean visible(CommandSender viewer, Player player) {
        return !(viewer instanceof Player online) || online.equals(player) || online.canSee(player);
    }

    /** Adds the arguments and executors to the root literal. */
    protected abstract void build(LiteralArgumentBuilder<CommandSourceStack> root);

    protected abstract String description();
}
