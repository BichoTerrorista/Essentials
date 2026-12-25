package essentials.command.gamemode;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.message.LegacyFormat;
import essentials.message.MessageStyle;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Optional;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.GameMode;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * {@code /gm <mode> [player]}.
 *
 * <p>Permissions are checked inside the handlers instead of {@code requires(...)} on purpose, so
 * the player sees the configured denial message rather than "Unknown command".
 */
public final class GameModeCommand extends FeatureCommand {

    private volatile GameModes modes;

    public GameModeCommand(JavaPlugin plugin) {
        super(plugin, "gamemode");
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        GameModes loaded = GameModes.from(yaml, this.plugin.getSLF4JLogger());
        return () -> this.modes = loaded;
    }

    public GameModes modes() {
        return this.modes;
    }

    @Override
    protected String description() {
        return Language.of("Muda o modo de jogo de um jogador", "Change the gamemode of a player");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(this::usage)
                .then(Commands.argument(Language.argument("mode"), StringArgumentType.word())
                        .suggests((context, builder) -> suggest(this.modes.suggestions(), builder))
                        .executes(this::self)
                        .then(Commands.argument(Language.argument("player"), StringArgumentType.word())
                                .suggests((context, builder) -> suggestPlayers(context, builder))
                                .executes(this::other)));
    }

    private int usage(CommandContext<CommandSourceStack> context) {
        CommandSender sender = context.getSource().getSender();
        CommandConfig config = config();
        String key = CommandConfig.allowed(sender, config.usePermission()) ? "uso" : "sem-permissao";
        config.messages().send(sender, key, Placeholder.unparsed("comando", config.name()));
        return 0;
    }

    private int self(CommandContext<CommandSourceStack> context) {
        Player player = allowedPlayer(context.getSource());
        return player == null ? 0 : changeMode(context, player);
    }

    private int other(CommandContext<CommandSourceStack> context) {
        CommandSender sender = context.getSource().getSender();
        CommandConfig config = config();
        if (!CommandConfig.allowed(sender, config.usePermission())
                || !CommandConfig.allowed(sender, config.othersPermission())) {
            config.messages().send(sender, "sem-permissao");
            return 0;
        }
        String name = StringArgumentType.getString(context, Language.argument("player"));
        Player target = visiblePlayer(sender, name);
        if (target == null) {
            config.messages().send(sender, "jogador-offline", Placeholder.unparsed("player", name));
            return 0;
        }
        return changeMode(context, target);
    }

    private int changeMode(CommandContext<CommandSourceStack> context, Player target) {
        CommandSourceStack source = context.getSource();
        CommandSender sender = source.getSender();
        CommandConfig config = config();
        GameModes current = this.modes;
        Optional<GameMode> resolved = current.resolve(StringArgumentType.getString(context, Language.argument("mode")));
        if (resolved.isEmpty()) {
            config.messages().send(sender, "uso", Placeholder.unparsed("comando", config.name()));
            return 0;
        }

        GameMode mode = resolved.get();
        // Entity work belongs to the owning thread: Folia-safe, and immediate on plain Paper.
        target.getScheduler().run(this.plugin, task -> target.setGameMode(mode), () -> { });

        TagResolver modeName = Placeholder.component("mode",
                config.messages().render(sender, LegacyFormat.toMiniMessage(current.names().get(mode))));
        if (target.equals(source.getExecutor())) {
            config.messages().send(sender, "modo-alterado", modeName);
        } else {
            config.messages().send(sender, "modo-alterado-outro",
                    Placeholder.unparsed("player", target.getName()), modeName);
        }
        return Command.SINGLE_SUCCESS;
    }
}
