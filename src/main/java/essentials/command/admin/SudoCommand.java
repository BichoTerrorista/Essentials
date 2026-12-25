package essentials.command.admin;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /sudo <player> <message or /command>}: makes a player say or run something. */
public final class SudoCommand extends FeatureCommand {

    public SudoCommand(JavaPlugin plugin) {
        super(plugin, "sudo");
    }

    @Override
    protected String description() {
        return Language.of("Faz um jogador enviar uma mensagem ou usar um comando", "Make a player send a message or run a command");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(this::usage).then(Commands.argument(Language.argument("player"), StringArgumentType.word())
                .suggests(FeatureCommand::suggestPlayers)
                .executes(this::usage)
                .then(Commands.argument(Language.argument("action"), StringArgumentType.greedyString())
                        .executes(this::force)));
    }

    private int usage(CommandContext<CommandSourceStack> context) {
        CommandSender sender = context.getSource().getSender();
        CommandConfig current = config();
        String key = CommandConfig.allowed(sender, current.usePermission()) ? "uso" : "sem-permissao";
        current.messages().send(sender, key, Placeholder.unparsed("comando", current.name()));
        return 0;
    }

    private int force(CommandContext<CommandSourceStack> context) {
        CommandSender sender = context.getSource().getSender();
        CommandConfig current = config();
        if (!CommandConfig.allowed(sender, current.usePermission())) {
            current.messages().send(sender, "sem-permissao");
            return 0;
        }
        String name = StringArgumentType.getString(context, Language.argument("player"));
        Player target = visiblePlayer(sender, name);
        if (target == null) {
            current.messages().send(sender, "jogador-offline", Placeholder.unparsed("player", name));
            return 0;
        }
        // Forcing an operator would hand whoever can use /sudo everything an operator can do.
        if (sender instanceof Player && !sender.isOp() && !sender.equals(target)
                && (target.isOp() || target.hasPermission("essentials.sudo.isento"))) {
            current.messages().send(sender, "protegido", Placeholder.unparsed("player", target.getName()));
            return 0;
        }
        String action = StringArgumentType.getString(context, Language.argument("action"));
        this.plugin.getSLF4JLogger().info(Language.of("{} usou sudo em {}: {}",
                    "{} used sudo on {}: {}"), sender.getName(), target.getName(), action);
        // Chatting a line that starts with "/" runs it as a command, like typing it would.
        target.getScheduler().run(this.plugin, task -> target.chat(action), () -> { });
        current.messages().send(sender, "executado",
                Placeholder.unparsed("player", target.getName()), Placeholder.unparsed("acao", action));
        return Command.SINGLE_SUCCESS;
    }
}
