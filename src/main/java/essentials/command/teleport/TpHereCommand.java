package essentials.command.teleport;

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

/** {@code /tphere <player>}. */
public final class TpHereCommand extends FeatureCommand {

    public TpHereCommand(JavaPlugin plugin) {
        super(plugin, "teleporte", "tphere");
    }

    @Override
    protected String description() {
        return Language.of("Traz um jogador até você", "Bring a player to you");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            CommandSender sender = context.getSource().getSender();
            CommandConfig config = config();
            String key = CommandConfig.allowed(sender, config.usePermission()) ? "uso" : "sem-permissao";
            config.messages().send(sender, key, Placeholder.unparsed("comando", config.name()));
            return 0;
        }).then(Commands.argument(Language.argument("player"), StringArgumentType.word())
                .suggests((context, builder) -> suggestPlayers(context, builder))
                .executes(context -> {
                    Player player = allowedPlayer(context.getSource());
                    if (player == null) {
                        return 0;
                    }
                    String name = StringArgumentType.getString(context, Language.argument("player"));
                    Player target = visiblePlayer(player, name);
                    if (target == null) {
                        config().messages().send(player, "jogador-offline", Placeholder.unparsed("player", name));
                        return 0;
                    }
                    if (target.equals(player)) {
                        config().messages().send(player, "voce-mesmo");
                        return 0;
                    }
                    target.getScheduler().run(this.plugin,
                            task -> target.teleportAsync(player.getLocation()), () -> { });
                    config().messages().send(player, "puxado", Placeholder.unparsed("player", target.getName()));
                    config().messages().send(target, "foi-puxado", Placeholder.unparsed("player", player.getName()));
                    return Command.SINGLE_SUCCESS;
                }));
    }
}
