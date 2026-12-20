package essentials.listener;

import essentials.config.GeneralSettings;
import essentials.config.ServerSettings;
import essentials.whitelist.WhitelistService;
import java.util.function.Supplier;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerListPingEvent;

/** The text and the size of the server in the server list. */
public final class ServerListListener implements Listener {

    private final Supplier<GeneralSettings> settings;
    private final WhitelistService whitelist;

    public ServerListListener(Supplier<GeneralSettings> settings, WhitelistService whitelist) {
        this.settings = settings;
        this.whitelist = whitelist;
    }

    @EventHandler
    public void onPing(ServerListPingEvent event) {
        GeneralSettings current = this.settings.get();
        ServerSettings server = current.server();
        if (server.motd().enabled()) {
            String text = this.whitelist.on() ? server.motd().maintenance() : server.motd().normal();
            event.motd(current.messages().render(null, text));
        }
        if (server.slots().enabled()) {
            event.setMaxPlayers(server.slots().limit());
        }
    }
}
