package essentials.custom;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import essentials.command.CommandConfig;
import essentials.config.Language;
import essentials.config.YamlFiles;
import essentials.message.Links;
import essentials.message.Messages;
import essentials.message.PlaceholderNames;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.slf4j.Logger;

/** The commands made by the admin in personalizados/comandos.yml. */
public final class CustomCommandService {

    private static final String FILE = "personalizados/comandos.yml";

    private final JavaPlugin plugin;
    private final Logger logger;
    private final Supplier<Messages> messages;
    private volatile Map<String, CustomCommand> byName = Map.of();
    /** The names registered for this file; {@code null} until then. */
    private volatile Set<String> registered;

    /** @param messages the general ones, also used to fill the placeholders */
    public CustomCommandService(JavaPlugin plugin, Supplier<Messages> messages) {
        this.plugin = plugin;
        this.logger = plugin.getSLF4JLogger();
        this.messages = messages;
    }

    /**
     * Reads the file without changing anything yet.
     *
     * @return the action that puts the new commands in use
     * @throws IllegalStateException when the file is not valid YAML
     */
    public Runnable prepare() {
        YamlConfiguration yaml = YamlFiles.loadAsWritten(this.plugin, FILE);
        ConfigurationSection list = yaml.isConfigurationSection("comandos")
                ? yaml.getConfigurationSection("comandos") : yaml;
        Map<String, CustomCommand> found = new HashMap<>();
        for (String key : list.getKeys(false)) {
            ConfigurationSection section = list.getConfigurationSection(key);
            CustomCommand command = section == null ? null : CustomCommand.from(section, this.logger);
            if (command == null) {
                continue;
            }
            for (String name : command.names()) {
                if (found.putIfAbsent(name, command) != null) {
                    this.logger.warn(Language.of("{}, {}: /{} já foi usado mais acima.",
                    "{}, {}: /{} was already used above."), Language.file(FILE), key, name);
                }
            }
        }
        Map<String, CustomCommand> written = Map.copyOf(found);
        found.replaceAll((name, command) -> {
            if (!endless(command, written)) {
                return command;
            }
            this.logger.warn(Language.of("{}: o forcar-comando de /{} volta para ele mesmo e foi ignorado.",
                    "{}: the force-command of /{} comes back to itself and was ignored."), Language.file(FILE), name);
            return command.withoutForce();
        });
        return () -> {
            this.byName = Map.copyOf(found);
            warnUnregistered();
        };
    }

    /** Whether commands that run each other would never stop. */
    private static boolean endless(CustomCommand start, Map<String, CustomCommand> all) {
        Set<CustomCommand> seen = new HashSet<>();
        for (CustomCommand next = start; next != null; next = all.get(next.forcedName())) {
            if (!seen.add(next)) {
                return true;
            }
        }
        return false;
    }

    private void warnUnregistered() {
        Set<String> known = this.registered;
        if (known != null) {
            this.byName.keySet().stream().filter(name -> !known.contains(name)).forEach(name ->
                    this.logger.warn(Language.of("{}: /{} é novo e funciona depois de reiniciar o servidor.",
                    "{}: /{} is new and works after a restart."), Language.file(FILE), name));
        }
    }

    /** Registers the commands, adding their names to {@code taken}. */
    public void register(Commands registrar, Set<String> taken) {
        Set<String> own = new HashSet<>();
        for (String name : this.byName.keySet()) {
            if (!taken.add(name)) {
                this.logger.warn(Language.of("{}: /{} já é um comando deste plugin. Desative ou renomeie ele em \"comandos\" primeiro.",
                    "{}: /{} is already a command of this plugin. Disable or rename it in \"commands\" first."),
                        Language.file(FILE), name);
                continue;
            }
            own.add(name);
            registrar.register(Commands.literal(name)
                    // A command removed on reload is hidden right away.
                    .requires(source -> this.byName.containsKey(name))
                    .executes(context -> run(context.getSource(), name, ""))
                    .then(Commands.argument(Language.argument("args"), StringArgumentType.greedyString())
                            .executes(context -> run(context.getSource(), name,
                                    StringArgumentType.getString(context, Language.argument("args")).trim())))
                    .build(), Language.of("Comando personalizado", "Custom command"));
        }
        this.registered = Set.copyOf(own);
    }

    private int run(CommandSourceStack source, String name, String args) {
        CommandSender sender = source.getSender();
        CustomCommand command = this.byName.get(name);
        if (command == null) {
            return 0;
        }
        Messages renderer = this.messages.get();
        if (!CommandConfig.allowed(sender, command.permission())) {
            renderer.send(sender, "sem-permissao");
            return 0;
        }
        // The console may use them too, without what only makes sense for a player.
        Player player = source.getExecutor() instanceof Player executor ? executor : null;
        CommandSender user = player != null ? player : sender;
        TagResolver values = TagResolver.resolver(
                Placeholder.unparsed("player", user.getName()), Placeholder.unparsed("args", args));
        if (command.needsArgument() && args.isEmpty()) {
            if (!command.usage().isEmpty()) {
                sender.sendMessage(renderer.render(user, command.usage(), values));
            }
            return 0;
        }

        show(user, user, command.own(), renderer, values);
        show(everyone(), user, command.broadcast(), renderer, values);
        if (player != null && !command.sound().isEmpty()) {
            player.playSound(player.getLocation(), command.sound(), 1f, 1f);
        }
        if (player != null && !command.force().isEmpty()) {
            // Chatting a line that starts with "/" runs it as a command, like typing it would.
            player.chat(PlaceholderNames.replace(command.force(), "jogador", player.getName()).replace("{args}", args).trim());
        }
        return Command.SINGLE_SUCCESS;
    }

    private static Audience everyone() {
        List<Audience> all = new ArrayList<>(Bukkit.getOnlinePlayers());
        all.add(Bukkit.getConsoleSender());
        return Audience.audience(all);
    }

    /** @param subject who used the command, to whom the placeholders refer */
    private static void show(Audience audience, CommandSender subject, CustomCommand.Texts texts,
                             Messages renderer, TagResolver values) {
        if (!texts.chat().isEmpty()) {
            audience.sendMessage(Links.clickable(renderer.render(subject, texts.chat(), values)));
        }
        if (!texts.title().isEmpty()) {
            audience.showTitle(Title.title(renderer.render(subject, texts.title(), values), Component.empty()));
        }
        if (!texts.actionbar().isEmpty()) {
            audience.sendActionBar(renderer.render(subject, texts.actionbar(), values));
        }
    }
}
