package essentials.listener;

import essentials.command.teleport.TpCommand;
import java.util.List;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

/**
 * Stops the game's own teleport command from sending a player to themselves. The commands of the
 * plugin check it on their own.
 */
public final class SelfTeleportListener implements Listener {

    /** {@code /tp} is not here: the plugin replaces it. */
    private static final Set<String> VANILLA = Set.of("teleport", "minecraft:tp", "minecraft:teleport");

    private final TpCommand tp;

    public SelfTeleportListener(TpCommand tp) {
        this.tp = tp;
    }

    @EventHandler(ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        // Runs for every command typed: only the ones it is about are taken apart.
        if (!VANILLA.contains(CommandProtectionListener.token(event.getMessage()))) {
            return;
        }
        String[] words = event.getMessage().substring(1).trim().split("\\s+");
        // One argument is a destination; two are who moves and the destination.
        if (words.length < 2 || words.length > 3) {
            return;
        }
        Player player = event.getPlayer();
        List<Entity> moved = words.length == 2 ? List.of(player) : find(player, words[1]);
        List<Entity> destination = find(player, words[words.length - 1]);
        if (moved.size() == 1 && destination.size() == 1 && moved.getFirst().equals(destination.getFirst())) {
            event.setCancelled(true);
            this.tp.config().messages().send(player, "voce-mesmo");
        }
    }

    private static List<Entity> find(Player sender, String argument) {
        if (argument.startsWith("@")) {
            try {
                return Bukkit.selectEntities(sender, argument);
            } catch (IllegalArgumentException invalid) {
                // The game reports the bad selector itself.
                return List.of();
            }
        }
        Player found = Bukkit.getPlayerExact(argument);
        return found == null ? List.of() : List.of(found);
    }
}
