package essentials.command.kit;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import essentials.config.Language;
import essentials.kit.Durations;
import essentials.kit.Kit;
import essentials.kit.KitService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /editarkit itens|nome|espera}. */
public final class EditKitCommand extends KitAdminCommand {

    public EditKitCommand(JavaPlugin plugin, KitService kits) {
        super(plugin, kits, "editarkit");
    }

    @Override
    protected String description() {
        return Language.of("Edita um kit", "Edit a kit");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> help(context));
        // In the two languages, and the words of earlier versions.
        for (String word : List.of("itens", "items")) {
            root.then(Commands.literal(word)
                    .executes(context -> help(context))
                    .then(kitArgument().executes(context -> items(context))));
        }
        for (String word : List.of("nome", "name", "display")) {
            root.then(Commands.literal(word)
                    .executes(context -> help(context))
                    .then(kitArgument().then(Commands.argument(Language.argument("value"), StringArgumentType.greedyString())
                            .executes(context -> display(context)))));
        }
        for (String word : List.of("espera", "cooldown", "delay")) {
            root.then(Commands.literal(word)
                    .executes(context -> help(context))
                    .then(kitArgument().then(Commands.argument(Language.argument("value"), StringArgumentType.word())
                            .executes(context -> delay(context)))));
        }
    }

    private RequiredArgumentBuilder<CommandSourceStack, String> kitArgument() {
        return Commands.argument(Language.argument("kit"), StringArgumentType.word())
                .suggests((context, builder) -> suggest(this.kits.names(), builder));
    }

    private int help(CommandContext<CommandSourceStack> context) {
        CommandSender sender = allowedSender(context.getSource());
        if (sender == null) {
            return 0;
        }
        var command = Placeholder.unparsed("comando", config().name());
        for (String line : new String[] {"ajuda-titulo", "ajuda-itens", "ajuda-nome", "ajuda-espera"}) {
            config().messages().send(sender, line, command);
        }
        return 0;
    }

    private Optional<Kit> kit(CommandContext<CommandSourceStack> context, CommandSender sender) {
        String name = StringArgumentType.getString(context, Language.argument("kit"));
        Optional<Kit> kit = this.kits.find(name);
        if (kit.isEmpty()) {
            config().messages().send(sender, "nao-encontrado", Placeholder.unparsed("nome", name));
        }
        return kit;
    }

    private static TagResolver tags(Kit kit) {
        return TagResolver.resolver(
                Placeholder.component("kit", kit.displayName()), Placeholder.unparsed("nome", kit.name()));
    }

    private int items(CommandContext<CommandSourceStack> context) {
        Player player = allowedPlayer(context.getSource());
        if (player == null) {
            return 0;
        }
        Optional<Kit> kit = kit(context, player);
        if (kit.isEmpty()) {
            return 0;
        }
        TagResolver tags = tags(kit.get());
        boolean opened = this.kits.openEditor(player, kit.get(),
                config().messages().component(player, "titulo", tags),
                () -> config().messages().send(player, "itens", tags),
                () -> config().messages().send(player, "apagado", tags));
        if (!opened) {
            config().messages().send(player, "ja-editando", tags);
        }
        return opened ? Command.SINGLE_SUCCESS : 0;
    }

    private int display(CommandContext<CommandSourceStack> context) {
        CommandSender sender = allowedSender(context.getSource());
        Optional<Kit> found = sender == null ? Optional.empty() : kit(context, sender);
        if (found.isEmpty()) {
            return 0;
        }
        String value = StringArgumentType.getString(context, Language.argument("value")).trim();
        Kit changed = found.get().withDisplay(value);
        this.kits.update(changed);
        config().messages().send(sender, "nome-alterado", tags(changed), Placeholder.unparsed("valor", value));
        return Command.SINGLE_SUCCESS;
    }

    private int delay(CommandContext<CommandSourceStack> context) {
        CommandSender sender = allowedSender(context.getSource());
        Optional<Kit> found = sender == null ? Optional.empty() : kit(context, sender);
        if (found.isEmpty()) {
            return 0;
        }
        OptionalLong delay = Durations.parse(StringArgumentType.getString(context, Language.argument("value")));
        if (delay.isEmpty()) {
            config().messages().send(sender, "tempo-invalido");
            return 0;
        }
        Kit changed = found.get().withDelay(delay.getAsLong());
        this.kits.update(changed);
        config().messages().send(sender, "espera-alterada", tags(changed),
                Placeholder.unparsed("valor", StringArgumentType.getString(context, Language.argument("value"))));
        return Command.SINGLE_SUCCESS;
    }
}
