package essentials.listener;

import essentials.tpa.TpaService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

/** A request does not outlive the players in it. */
public final class TpaListener implements Listener {

    private final TpaService requests;

    public TpaListener(TpaService requests) {
        this.requests = requests;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.requests.forget(event.getPlayer().getUniqueId());
    }
}
