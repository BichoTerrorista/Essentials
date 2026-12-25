package essentials.command.kit;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.config.Language;
import essentials.kit.KitService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /delkit <name>}. */
public final class DeleteKitCommand extends KitAdminCommand {

    public DeleteKitCommand(JavaPlugin plugin, KitService kits) {
        super(plugin, kits, "delkit");
    }

    @Override
    protected String description() {
        return Language.of("Apaga um kit", "Delete a kit");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            CommandSender sender = allowedSender(context.getSource());
            if (sender != null) {
                config().messages().send(sender, "uso", Placeholder.unparsed("comando", config().name()));
            }
            return 0;
        }).then(Commands.argument(Language.argument("kit"), StringArgumentType.word())
                .suggests((context, builder) -> suggest(this.kits.names(), builder))
                .executes(context -> {
                    CommandSender sender = allowedSender(context.getSource());
                    if (sender == null) {
                        return 0;
                    }
                    String name = StringArgumentType.getString(context, Language.argument("kit"));
                    if (!this.kits.delete(name)) {
                        config().messages().send(sender, "nao-encontrado", Placeholder.unparsed("nome", name));
                        return 0;
                    }
                    config().messages().send(sender, "deletado");
                    return Command.SINGLE_SUCCESS;
                }));
    }
}
