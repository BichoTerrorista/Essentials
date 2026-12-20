package essentials.board;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scoreboard.Scoreboard;

/**
 * One scoreboard of its own for each player, shared by the tab list (teams) and the sidebar (objective),
 * so neither of them changes what the other one shows. Only touched on the server thread.
 */
public final class PlayerBoards implements Listener {

    private final Map<UUID, Scoreboard> boards = new ConcurrentHashMap<>();

    /** The player's scoreboard, made and given to the player the first time. */
    public Scoreboard of(Player player) {
        return this.boards.computeIfAbsent(player.getUniqueId(), id -> {
            Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
            player.setScoreboard(board);
            return board;
        });
    }

    /** Gives the normal server scoreboard back to everyone. */
    public void releaseAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (this.boards.remove(player.getUniqueId()) != null) {
                player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
            }
        }
        this.boards.clear();
    }

    /** Whether the scoreboard manager exists: servers without per-player scoreboards have none. */
    public static boolean supported() {
        try {
            return Bukkit.getScoreboardManager() != null;
        } catch (UnsupportedOperationException | IllegalStateException unsupported) {
            return false;
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.boards.remove(event.getPlayer().getUniqueId());
    }
}
