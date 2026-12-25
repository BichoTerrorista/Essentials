package essentials.command.info;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.message.LegacyFormat;
import essentials.message.MessageStyle;
import essentials.message.Messages;
import essentials.vanish.VanishService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.Messenger;

/** {@code /online}: the servers of the network with their players, or only this one without a proxy. */
public final class OnlineCommand extends FeatureCommand {

    private final VanishService vanish;
    private final NetworkPlayers network;
    private volatile boolean showServers;
    private volatile Set<String> hidden = Set.of();
    /** How the admin wants some servers to be shown, already in MiniMessage. */
    private volatile Map<String, String> names = Map.of();

    public OnlineCommand(JavaPlugin plugin, VanishService vanish) {
        super(plugin, "online");
        this.vanish = vanish;
        this.network = new NetworkPlayers(plugin);
    }

    /** Opens the channel to the proxy. */
    public void openChannel() {
        Messenger messenger = this.plugin.getServer().getMessenger();
        messenger.registerOutgoingPluginChannel(this.plugin, NetworkPlayers.CHANNEL);
        messenger.registerIncomingPluginChannel(this.plugin, NetworkPlayers.CHANNEL, this.network);
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        boolean show = yaml.getBoolean("mostrar-servidores");
        Set<String> hide = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        yaml.getStringList("servidores-ocultos").forEach(name -> hide.add(name.trim()));
        Map<String, String> shown = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        ConfigurationSection section = yaml.getConfigurationSection("nomes-dos-servidores");
        if (section != null) {
            section.getValues(false).forEach((server, name) ->
                    shown.put(server, LegacyFormat.toMiniMessage(String.valueOf(name))));
        }
        return () -> {
            this.showServers = show;
            this.hidden = hide;
            this.names = shown;
        };
    }

    @Override
    protected String description() {
        return Language.of("Mostra quantos jogadores estão online", "Show how many players are online");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            CommandSender sender = context.getSource().getSender();
            if (!CommandConfig.allowed(sender, config().usePermission())) {
                config().messages().send(sender, "sem-permissao");
                return 0;
            }
            Player carrier = this.showServers ? carrier(sender) : null;
            if (carrier == null) {
                sendHere(sender);
            } else {
                this.network.ask(carrier, answer -> show(sender, answer));
            }
            return Command.SINGLE_SUCCESS;
        });
    }

    /** Who takes the question to the proxy: for the console, anyone; null without a proxy. */
    private static Player carrier(CommandSender sender) {
        if (sender instanceof Player player) {
            return NetworkPlayers.available(player) ? player : null;
        }
        return Bukkit.getOnlinePlayers().stream().filter(NetworkPlayers::available).findAny().orElse(null);
    }

    private int here() {
        return Math.max(0, Bukkit.getOnlinePlayers().size() - this.vanish.count());
    }

    private void sendHere(CommandSender sender) {
        config().messages().send(sender, "online", amount(here()));
    }

    private void show(CommandSender sender, NetworkPlayers.Network network) {
        Map<String, Integer> counts = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        counts.putAll(network.counts());
        // The proxy also counts who is vanished here.
        counts.computeIfPresent(network.current(), (name, count) -> here());
        this.hidden.forEach(counts::remove);
        if (counts.isEmpty()) {
            sendHere(sender);
            return;
        }
        Messages messages = config().messages();
        messages.send(sender, "titulo", amount(counts.values().stream().mapToInt(Integer::intValue).sum()));
        // The fullest first; the ones with the same number stay in alphabetical order.
        List<Map.Entry<String, Integer>> servers = counts.entrySet().stream()
                .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder())).toList();
        for (Map.Entry<String, Integer> server : servers) {
            messages.send(sender, server.getKey().equalsIgnoreCase(network.current()) ? "linha-atual" : "linha",
                    Placeholder.component("servidor", name(sender, server.getKey())),
                    Placeholder.component("jogadores", players(sender, server.getValue())), amount(server.getValue()));
        }
        messages.send(sender, "rodape");
    }

    private Component name(CommandSender viewer, String server) {
        String chosen = this.names.get(server);
        return chosen == null || chosen.isBlank() ? Component.text(displayName(server))
                : config().messages().render(viewer, chosen);
    }

    private Component players(CommandSender viewer, int amount) {
        String text = amount == 0 ? "jogadores-nenhum" : amount == 1 ? "jogadores-um" : "jogadores-varios";
        return config().messages().component(viewer, text, amount(amount));
    }

    /** The name of velocity.toml as it is shown: "sky-block" becomes "Sky Block". */
    static String displayName(String server) {
        StringBuilder name = new StringBuilder(server.length());
        boolean start = true;
        for (char c : server.toCharArray()) {
            char shown = c == '-' || c == '_' ? ' ' : c;
            name.append(start ? Character.toUpperCase(shown) : shown);
            start = shown == ' ';
        }
        return name.toString();
    }

    private static TagResolver amount(int amount) {
        return Placeholder.unparsed("quantidade", Integer.toString(amount));
    }
}
