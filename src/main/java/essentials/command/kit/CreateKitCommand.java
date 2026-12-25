package essentials.command.kit;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.config.Language;
import essentials.kit.Durations;
import essentials.kit.KitService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.OptionalLong;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /createkit <name> <display> <time>}; the display may have spaces. */
public final class CreateKitCommand extends KitAdminCommand {

    public CreateKitCommand(JavaPlugin plugin, KitService kits) {
        super(plugin, kits, "createkit");
    }

    @Override
    protected String description() {
        return Language.of("Cria um kit", "Create a kit");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> usage(allowedSender(context.getSource())))
                .then(Commands.argument(Language.argument("kit"), StringArgumentType.word())
                        .executes(context -> usage(allowedSender(context.getSource())))
                        .then(Commands.argument(Language.argument("rest"), StringArgumentType.greedyString())
                                .executes(context -> {
                                    CommandSender sender = allowedSender(context.getSource());
                                    return sender == null ? 0 : create(sender,
                                            StringArgumentType.getString(context, Language.argument("kit")),
                                            StringArgumentType.getString(context, Language.argument("rest")).trim());
                                })));
    }

    private int usage(CommandSender sender) {
        if (sender != null) {
            config().messages().send(sender, "uso", Placeholder.unparsed("comando", config().name()));
        }
        return 0;
    }

    /** The last word is the time, everything before it is the display. */
    private int create(CommandSender sender, String name, String rest) {
        int split = rest.lastIndexOf(' ');
        if (split < 0) {
            return usage(sender);
        }
        if (!KitService.validName(name)) {
            config().messages().send(sender, "nome-invalido");
            return 0;
        }
        OptionalLong delay = Durations.parse(rest.substring(split + 1));
        if (delay.isEmpty()) {
            config().messages().send(sender, "tempo-invalido");
            return 0;
        }
        boolean created = this.kits.create(name, rest.substring(0, split).trim(), delay.getAsLong());
        config().messages().send(sender, created ? "criado" : "ja-existe");
        return created ? Command.SINGLE_SUCCESS : 0;
    }
}
