package essentials.command.info;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /ping [player]}. */
public final class PingCommand extends FeatureCommand {

    public PingCommand(JavaPlugin plugin) {
        super(plugin, "ping");
    }

    @Override
    protected String description() {
        return Language.of("Mostra o ping de um jogador", "Show the ping of a player");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            CommandSender sender = context.getSource().getSender();
            CommandConfig config = config();
            if (!CommandConfig.allowed(sender, config.usePermission())) {
                config.messages().send(sender, "sem-permissao");
                return 0;
            }
            if (!(sender instanceof Player player)) {
                config.messages().send(sender, "uso", Placeholder.unparsed("comando", config.name()));
                return 0;
            }
            config.messages().send(player, "proprio",
                    Placeholder.unparsed("ping", Integer.toString(player.getPing())));
            return Command.SINGLE_SUCCESS;
        }).then(Commands.argument(Language.argument("player"), StringArgumentType.word())
                .suggests((context, builder) -> suggestPlayers(context, builder))
                .executes(context -> {
                    CommandSender sender = context.getSource().getSender();
                    CommandConfig config = config();
                    if (!CommandConfig.allowed(sender, config.usePermission())) {
                        config.messages().send(sender, "sem-permissao");
                        return 0;
                    }
                    String name = StringArgumentType.getString(context, Language.argument("player"));
                    Player target = visiblePlayer(sender, name);
                    if (target == null) {
                        config.messages().send(sender, "jogador-offline", Placeholder.unparsed("player", name));
                        return 0;
                    }
                    config.messages().send(sender, "outro",
                            Placeholder.unparsed("player", target.getName()),
                            Placeholder.unparsed("ping", Integer.toString(target.getPing())));
                    return Command.SINGLE_SUCCESS;
                }));
    }
}
