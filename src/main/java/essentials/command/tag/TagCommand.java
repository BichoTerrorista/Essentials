package essentials.command.tag;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.group.Group;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * {@code /tag <player>} lists every LuckPerms group as a clickable button; {@code /tag <player> <group>}
 * makes that group the player's only one (the buttons run this). Needs LuckPerms; without it the
 * command only says so.
 */
public final class TagCommand extends FeatureCommand {

    /** Both end up inside a click command, so they carry nothing but name characters. */
    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_.]{1,32}");
    private static final Pattern GROUP_NAME = Pattern.compile("[A-Za-z0-9_.\\-]{1,64}");

    private volatile TagService service;

    public TagCommand(JavaPlugin plugin) {
        super(plugin, "tag");
    }

    @Override
    protected String description() {
        return Language.of("Escolhe a tag (grupo do LuckPerms) de um jogador", "Choose the tag (LuckPerms group) of a player");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(this::usage).then(Commands.argument(Language.argument("player"), StringArgumentType.word())
                .suggests(FeatureCommand::suggestPlayers)
                .executes(context -> run(context, null))
                .then(Commands.argument(Language.argument("grupo"), StringArgumentType.word())
                        .suggests((context, builder) -> suggest(groupNames(), builder))
                        .executes(context -> run(context, StringArgumentType.getString(context, Language.argument("grupo"))))));
    }

    private int usage(CommandContext<CommandSourceStack> context) {
        CommandSender sender = context.getSource().getSender();
        CommandConfig current = config();
        String key = CommandConfig.allowed(sender, current.usePermission()) ? "uso" : "sem-permissao";
        current.messages().send(sender, key, Placeholder.unparsed("comando", current.name()));
        return 0;
    }

    /** The LuckPerms API, or null when the plugin is not there. Its classes are only touched from here. */
    private TagService service() {
        TagService current = this.service;
        if (current == null && Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) {
            try {
                current = new TagService(LuckPermsProvider.get());
                this.service = current;
            } catch (IllegalStateException | LinkageError unavailable) {
                this.plugin.getSLF4JLogger().warn(Language.of("O LuckPerms não pôde ser usado pelo /tag: {}",
                    "LuckPerms could not be used by /tag: {}"), unavailable.toString());
            }
        }
        return current;
    }

    private List<String> groupNames() {
        try {
            TagService tags = service();
            return tags == null ? List.of() : tags.groups().stream().map(Group::getName).toList();
        } catch (LinkageError unavailable) {
            return List.of();
        }
    }

    private int run(CommandContext<CommandSourceStack> context, String groupName) {
        CommandSender sender = context.getSource().getSender();
        CommandConfig current = config();
        if (!CommandConfig.allowed(sender, current.usePermission())) {
            current.messages().send(sender, "sem-permissao");
            return 0;
        }
        String typed = StringArgumentType.getString(context, Language.argument("player"));
        if (!PLAYER_NAME.matcher(typed).matches() || (groupName != null && !GROUP_NAME.matcher(groupName).matches())) {
            return usage(context);
        }
        TagService tags;
        try {
            tags = service();
        } catch (LinkageError unavailable) {
            tags = null;
        }
        if (tags == null) {
            current.messages().send(sender, "sem-luckperms");
            return 0;
        }
        TagService luckPerms = tags;
        Optional<Player> online = Optional.ofNullable(visiblePlayer(sender, typed));
        String name = online.map(Player::getName).orElse(typed);
        CompletableFuture<UUID> uuid = online.map(player -> CompletableFuture.completedFuture(player.getUniqueId()))
                .orElseGet(() -> luckPerms.lookup(name));
        uuid.thenCompose(id -> {
            if (id == null) {
                current.messages().send(sender, "jogador-nao-encontrado", Placeholder.unparsed("player", name));
                return CompletableFuture.<Void>completedFuture(null);
            }
            return groupName == null ? list(luckPerms, sender, id, name) : set(luckPerms, sender, id, name, groupName);
        }).exceptionally(error -> {
            this.plugin.getSLF4JLogger().error(Language.of("/tag falhou para {}",
                    "/tag failed for {}"), name, error);
            current.messages().send(sender, "erro");
            return null;
        });
        return Command.SINGLE_SUCCESS;
    }

    private CompletableFuture<Void> list(TagService tags, CommandSender sender, UUID id, String name) {
        CommandConfig current = config();
        return tags.currentGroups(id).thenAccept(selected -> {
            current.messages().send(sender, "titulo", Placeholder.unparsed("player", name));
            for (Group group : tags.groups()) {
                current.messages().send(sender, selected.contains(group.getName()) ? "linha-selecionada" : "linha",
                        // Parsed: they are inside the click and hover of the line. Both are checked names.
                        Placeholder.parsed("player", name),
                        Placeholder.parsed("grupo", group.getName()),
                        Placeholder.parsed("comando", current.name()),
                        Placeholder.unparsed("nome", TagService.displayName(group)));
            }
        });
    }

    private CompletableFuture<Void> set(TagService tags, CommandSender sender, UUID id, String name, String groupName) {
        CommandConfig current = config();
        Group group = tags.group(groupName);
        if (group == null) {
            current.messages().send(sender, "grupo-inexistente", Placeholder.unparsed("grupo", groupName));
            return CompletableFuture.completedFuture(null);
        }
        return tags.setGroup(id, group.getName()).thenRun(() -> current.messages().send(sender, "definida",
                Placeholder.unparsed("player", name),
                Placeholder.unparsed("grupo", group.getName()),
                Placeholder.unparsed("nome", TagService.displayName(group))));
    }
}