package essentials.listener;

import essentials.config.GeneralSettings;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

/** Makes players wait before repeating the commands listed in "espera-comandos". */
public final class CommandDelayListener implements Listener {

    private record Use(UUID player, String command) {
    }

    private final Supplier<GeneralSettings> settings;
    /** When each cooldown ends, in milliseconds. Survives relogging on purpose. */
    private final Map<Use, Long> cooldowns = new ConcurrentHashMap<>();

    public CommandDelayListener(Supplier<GeneralSettings> settings) {
        this.settings = settings;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Map<String, Integer> configured = this.settings.get().rules().commandDelays();
        if (configured.isEmpty()) {
            return;
        }
        String typed = event.getMessage().substring(1).split(" ", 2)[0].toLowerCase(Locale.ROOT);
        Map<String, Integer> delays = new HashMap<>();
        // Keyed by the real command, so that an alias such as /plugins shares the delay of /pl.
        configured.forEach((label, seconds) -> delays.put(canonical(label), seconds));
        String command = canonical(typed);
        Integer seconds = delays.get(command);
        if (seconds == null) {
            return;
        }

        long now = System.currentTimeMillis();
        this.cooldowns.values().removeIf(end -> end <= now);
        Use use = new Use(event.getPlayer().getUniqueId(), command);
        Long end = this.cooldowns.putIfAbsent(use, now + seconds * 1000L);
        if (end != null) {
            event.setCancelled(true);
            this.settings.get().messages().send(event.getPlayer(), "espera-comando",
                    Placeholder.unparsed("tempo", String.valueOf((end - now + 999) / 1000)));
        }
    }

    private static String canonical(String label) {
        Command command = Bukkit.getCommandMap().getCommand(label);
        return command == null ? label : command.getName().toLowerCase(Locale.ROOT);
    }
}
