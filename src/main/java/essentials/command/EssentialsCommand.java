package essentials.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import essentials.Essentials;
import essentials.config.GeneralSettings;
import essentials.config.Language;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import org.bukkit.command.CommandSender;

/** {@code /essentials reload}. */
public final class EssentialsCommand {

    private final Essentials plugin;

    public EssentialsCommand(Essentials plugin) {
        this.plugin = plugin;
    }

    public void register(Commands registrar) {
        registrar.register(Commands.literal("essentials")
                .executes(context -> run(context, false))
                .then(Commands.literal("reload").executes(context -> run(context, true)))
                .then(Commands.literal("recarregar").executes(context -> run(context, true)))
                .build(), Language.of("Recarrega as configurações do Essentials", "Reload the Essentials configuration"));
    }

    private int run(CommandContext<CommandSourceStack> context, boolean reload) {
        CommandSender sender = context.getSource().getSender();
        GeneralSettings settings = this.plugin.settings();
        if (!sender.hasPermission(settings.adminPermission())) {
            settings.messages().send(sender, "sem-permissao");
            return 0;
        }
        if (!reload) {
            settings.messages().send(sender, "uso");
            return 0;
        }
        boolean success = this.plugin.reload();
        // Read again so the answer already uses the new messages.
        this.plugin.settings().messages().send(sender, success ? "recarregado" : "erro-ao-recarregar");
        return success ? Command.SINGLE_SUCCESS : 0;
    }
}
