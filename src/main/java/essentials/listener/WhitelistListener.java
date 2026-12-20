package essentials.listener;

import essentials.config.GeneralSettings;
import essentials.whitelist.WhitelistService;
import java.util.function.Supplier;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;

/** Keeps whoever is not whitelisted out while the whitelist is on. */
public final class WhitelistListener implements Listener {

    private final WhitelistService whitelist;
    private final Supplier<GeneralSettings> settings;

    public WhitelistListener(WhitelistService whitelist, Supplier<GeneralSettings> settings) {
        this.whitelist = whitelist;
        this.settings = settings;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        if (!this.whitelist.on() || this.whitelist.listed(event.getName())
                || Bukkit.getOfflinePlayer(event.getUniqueId()).isOp()) {
            return;
        }
        GeneralSettings current = this.settings.get();
        event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_WHITELIST, current.messages().render(null,
                current.server().whitelistKick(), Placeholder.unparsed("player", event.getName())));
    }
}
