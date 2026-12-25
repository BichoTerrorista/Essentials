package essentials.command.nick;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.message.MessageStyle;
import essentials.nick.NickColor;
import essentials.nick.NickService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /nick <color>}: changes only the color of the player's own name in %essentials_nick%. */
public final class NickCommand extends FeatureCommand {

    private static final List<String> EXAMPLES = List.of("&e", "&#FFA600", "<gradient:#FFA600:#FF5555>");

    private final NickService nicks;

    public NickCommand(JavaPlugin plugin, NickService nicks) {
        super(plugin, "nick");
        this.nicks = nicks;
    }

    @Override
    protected String description() {
        return Language.of("Muda a cor do seu nome", "Change the color of your name");
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        boolean enabled = yaml.getBoolean("ativado");
        String permission = yaml.getString("permissoes.usar", "").trim();
        return () -> this.nicks.rules(enabled, permission);
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player != null) {
                explain(player, "uso");
            }
            return 0;
        });
        // The words of both languages work, whatever the one in use.
        for (String word : List.of("resetar", "reset")) {
            root.then(Commands.literal(word).executes(context -> {
                Player player = allowedPlayer(context.getSource());
                if (player == null) {
                    return 0;
                }
                this.nicks.clear(player);
                config().messages().send(player, "resetado", Placeholder.unparsed("nick", player.getName()));
                return Command.SINGLE_SUCCESS;
            }));
        }
        String argument = Language.argument("color");
        root.then(Commands.argument(argument, StringArgumentType.greedyString())
                .suggests((context, builder) -> suggest(EXAMPLES, builder))
                .executes(context -> {
                    Player player = allowedPlayer(context.getSource());
                    if (player == null) {
                        return 0;
                    }
                    NickColor nick = this.nicks.set(player, StringArgumentType.getString(context, argument));
                    if (nick == null) {
                        explain(player, "cor-invalida");
                        return 0;
                    }
                    config().messages().send(player, "alterado", Placeholder.component("nick", nick.component()));
                    return Command.SINGLE_SUCCESS;
                }));
    }

    private void explain(Player player, String key) {
        CommandConfig current = config();
        current.messages().send(player, key, Placeholder.unparsed("comando", current.name()),
                Placeholder.unparsed("exemplos", String.join("  ", EXAMPLES)));
    }
}
