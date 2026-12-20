package essentials.listener;

import essentials.config.GeneralSettings;
import essentials.config.ServerSettings;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.Plugin;

/** "Boas vindas": what a player sees on joining, and the commands of a first visit. */
public final class WelcomeListener implements Listener {

    private final Plugin plugin;
    private final Supplier<GeneralSettings> settings;
    private final Predicate<Player> skip;

    public WelcomeListener(Plugin plugin, Supplier<GeneralSettings> settings, Predicate<Player> skip) {
        this.plugin = plugin;
        this.settings = settings;
        this.skip = skip;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (this.skip.test(player)) {
            return;
        }
        ServerSettings.Welcome welcome = this.settings.get().server().welcome();
        if (!welcome.title().isEmpty() || !welcome.subtitle().isEmpty()) {
            player.showTitle(Title.title(render(player, welcome.title()), render(player, welcome.subtitle())));
        }
        if (!welcome.actionbar().isEmpty()) {
            player.sendActionBar(render(player, welcome.actionbar()));
        }
        if (!welcome.chat().isEmpty()) {
            player.sendMessage(render(player, welcome.chat()));
        }
        if (!player.hasPlayedBefore() && !welcome.commands().isEmpty()) {
            // A second later, when the other plugins are done with the newcomer.
            player.getScheduler().runDelayed(this.plugin,
                    task -> welcome.commands().forEach(player::performCommand), () -> { }, 20);
        }
    }

    private Component render(Player player, String text) {
        TagResolver name = Placeholder.unparsed("player", player.getName());
        return this.settings.get().messages().render(player, text, name);
    }
}
