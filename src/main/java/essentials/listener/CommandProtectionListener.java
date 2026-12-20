package essentials.listener;

import essentials.config.CommandProtectionSettings;
import essentials.config.GeneralSettings;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerCommandSendEvent;

/**
 * Players may only run the commands listed in config.yml ("Protecao comandos permitidos") or that belong
 * to a plugin listed in "Protecao comandos plugins". Everything else is denied before it reaches any
 * plugin and is hidden from the command list sent to the client. The commands of "Protecao comandos bloqueados"
 * are denied to everyone, even when their plugin is allowed. Players with the admin permission are
 * not affected.
 */
public final class CommandProtectionListener implements Listener {

    private final Supplier<GeneralSettings> settings;

    public CommandProtectionListener(Supplier<GeneralSettings> settings) {
        this.settings = settings;
    }

    private boolean active(Player player) {
        GeneralSettings general = this.settings.get();
        return general.commandProtection().enabled() && !player.hasPermission(general.adminPermission());
    }

    /** First word, lower case, without the slash ("/Essentials:Home x" gives "essentials:home"). */
    static String token(String typed) {
        int start = 0;
        while (start < typed.length() && (typed.charAt(start) == '/' || Character.isWhitespace(typed.charAt(start)))) {
            start++;
        }
        int end = start;
        while (end < typed.length() && !Character.isWhitespace(typed.charAt(end))) {
            end++;
        }
        return typed.substring(start, end).toLowerCase(Locale.ROOT);
    }

    /** "essentials:home" gives "home". */
    static String label(String typed) {
        String token = token(typed);
        return token.substring(token.lastIndexOf(':') + 1);
    }

    /** "essentials:home" gives "essentials"; no namespace gives "". */
    static String namespace(String typed) {
        String token = token(typed);
        int colon = token.indexOf(':');
        return colon < 0 ? "" : token.substring(0, colon);
    }

    private static boolean isStaff(GeneralSettings general, Player player) {
        CommandProtectionSettings protection = general.commandProtection();
        return protection.staffEnabled() && !protection.staffPermission().isEmpty()
                && player.hasPermission(protection.staffPermission());
    }

    /** The labels of each plugin, found in the server's command map; found again only when commands were added. */
    private record Known(int size, Map<String, Set<String>> byPlugin) {
    }

    private static volatile Known known = new Known(-1, Map.of());

    private static Map<String, Set<String>> labelsByPlugin() {
        Map<String, Command> all = Bukkit.getCommandMap().getKnownCommands();
        Known cached = known;
        if (cached.size() == all.size()) {
            return cached.byPlugin();
        }
        Map<String, Set<String>> byPlugin = new HashMap<>();
        for (String name : all.keySet()) {
            String namespace = namespace(name);
            if (!namespace.isEmpty()) {
                byPlugin.computeIfAbsent(namespace, key -> new HashSet<>()).add(label(name));
            }
        }
        known = new Known(all.size(), byPlugin);
        return byPlugin;
    }

    /** The commands that belong to the plugins listed for this player. */
    private static Set<String> pluginLabels(GeneralSettings general, Player player) {
        Set<String> plugins = new HashSet<>(general.commandProtection().everyone().plugins());
        if (isStaff(general, player)) {
            plugins.addAll(general.commandProtection().staff().plugins());
        }
        Set<String> labels = new HashSet<>();
        if (plugins.isEmpty()) {
            return labels;
        }
        Map<String, Set<String>> byPlugin = labelsByPlugin();
        for (String plugin : plugins) {
            labels.addAll(byPlugin.getOrDefault(plugin, Set.of()));
        }
        return labels;
    }

    private static boolean allowed(GeneralSettings general, Player player, String typed, Set<String> fromPlugins) {
        // "/plugin:command" is never accepted; the plain "/command" is the way in.
        if (!namespace(typed).isEmpty()) {
            return false;
        }
        String label = label(typed);
        CommandProtectionSettings protection = general.commandProtection();
        // The blocked list wins over every other: not even the allowed plugins and the staff get these.
        if (protection.blocked().allows(label)) {
            return false;
        }
        return protection.everyone().allows(label)
                || (isStaff(general, player) && protection.staff().allows(label))
                || fromPlugins.contains(label);
    }

    /** First, so that no other plugin sees a command that is denied. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        GeneralSettings general = this.settings.get();
        if (!active(player)) {
            return;
        }
        if (!allowed(general, player, event.getMessage(), pluginLabels(general, player))) {
            event.setCancelled(true);
            sendUnknown(player, event.getMessage());
        }
    }

    /** The vanilla "unknown command" error, translated by each client into its own language. */
    private static void sendUnknown(Player player, String typed) {
        String input = typed.startsWith("/") ? typed.substring(1) : typed;
        player.sendMessage(Component.translatable("command.unknown.command", NamedTextColor.RED));
        player.sendMessage(Component.text()
                .append(Component.text(input, NamedTextColor.RED, TextDecoration.UNDERLINED))
                .append(Component.translatable("command.context.here", NamedTextColor.RED, TextDecoration.ITALIC))
                .clickEvent(ClickEvent.suggestCommand("/" + input))
                .build());
    }

    /** The command list sent to the client: only the allowed ones stay. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCommandList(PlayerCommandSendEvent event) {
        Player player = event.getPlayer();
        GeneralSettings general = this.settings.get();
        if (!active(player)) {
            return;
        }
        Set<String> fromPlugins = pluginLabels(general, player);
        event.getCommands().removeIf(name -> !allowed(general, player, name, fromPlugins));
    }
}