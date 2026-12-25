package essentials.command.admin;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.whitelist.WhitelistService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /whitelist on|off|add|remove|list}. */
public final class WhitelistCommand extends FeatureCommand {

    /** Bedrock players joining through a proxy have a "." or "*" before the name. */
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_.*]{1,20}");

    private final WhitelistService whitelist;

    public WhitelistCommand(JavaPlugin plugin, WhitelistService whitelist) {
        super(plugin, "whitelist");
        this.whitelist = whitelist;
    }

    @Override
    protected String description() {
        return Language.of("Whitelist de manutenção", "Maintenance whitelist");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> run(context, this::usage));
        // The words of both languages work, whatever the one in use.
        for (String word : List.of("on", "ligar")) {
            root.then(action(word, (sender, current) -> {
                this.whitelist.turn(true);
                current.messages().send(sender, "ativada");
            }));
        }
        for (String word : List.of("off", "desligar")) {
            root.then(action(word, (sender, current) -> {
                this.whitelist.turn(false);
                current.messages().send(sender, "desativada");
            }));
        }
        for (String word : List.of("list", "listar")) {
            root.then(action(word, (sender, current) -> {
                List<String> names = this.whitelist.names();
                current.messages().send(sender, names.isEmpty() ? "lista-vazia" : "lista",
                        Placeholder.unparsed("quantidade", Integer.toString(names.size())),
                        Placeholder.unparsed("jogadores", String.join(", ", names)));
            }));
        }
        root.then(change("add", true));
        root.then(change("adicionar", true));
        root.then(change("remove", false));
        root.then(change("remover", false));
    }

    private LiteralArgumentBuilder<CommandSourceStack> action(
            String word, BiConsumer<CommandSender, CommandConfig> action) {
        return Commands.literal(word).executes(context -> run(context, action));
    }

    private LiteralArgumentBuilder<CommandSourceStack> change(String word, boolean add) {
        return Commands.literal(word)
                .executes(context -> run(context, this::usage))
                // Not word(): it would refuse the "*" of some Bedrock names.
                .then(Commands.argument(Language.argument("name"), StringArgumentType.greedyString())
                        .suggests((context, builder) -> add
                                ? suggestPlayers(context, builder)
                                : suggest(this.whitelist.names(), builder))
                        .executes(context -> run(context, (sender, current) -> {
                            String name = StringArgumentType.getString(context, Language.argument("name")).trim();
                            if (!NAME.matcher(name).matches()) {
                                current.messages().send(sender, "nome-invalido");
                                return;
                            }
                            boolean changed = add ? this.whitelist.add(name) : this.whitelist.remove(name);
                            String key = add
                                    ? changed ? "adicionado" : "ja-adicionado"
                                    : changed ? "removido" : "nao-esta";
                            current.messages().send(sender, key, Placeholder.unparsed("player", name));
                        })));
    }

    private void usage(CommandSender sender, CommandConfig current) {
        current.messages().send(sender, "uso", Placeholder.unparsed("comando", current.name()));
    }

    private int run(CommandContext<CommandSourceStack> context, BiConsumer<CommandSender, CommandConfig> action) {
        CommandSender sender = context.getSource().getSender();
        CommandConfig current = config();
        if (!CommandConfig.allowed(sender, current.usePermission())) {
            current.messages().send(sender, "sem-permissao");
            return 0;
        }
        action.accept(sender, current);
        return Command.SINGLE_SUCCESS;
    }
}
