package essentials.announcement;

import essentials.announcement.AnnouncementSettings.Announcement;
import essentials.config.Language;
import essentials.message.Links;
import essentials.message.Messages;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Collection;
import java.util.SplittableRandom;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** Sends the announcements of sistemas/anuncios.yml, one at a time. While they are off nothing runs. */
public final class AnnouncementService {

    private static final long TICKS = 20L;

    private final JavaPlugin plugin;
    private final Supplier<Messages> messages;
    private final AnnouncementQueue queue = new AnnouncementQueue(new SplittableRandom());
    private volatile AnnouncementSettings settings;
    private ScheduledTask clock;

    /** @param messages the general ones, used to fill the placeholders */
    public AnnouncementService(JavaPlugin plugin, Supplier<Messages> messages) {
        this.plugin = plugin;
        this.messages = messages;
    }

    /** Puts the settings in use. The countdown only starts over when the time between two changed. */
    public void apply(AnnouncementSettings next) {
        AnnouncementSettings previous = this.settings;
        this.settings = next;
        boolean on = next.enabled() && !next.announcements().isEmpty();
        if (this.clock != null && (!on || previous.seconds() != next.seconds())) {
            this.clock.cancel();
            this.clock = null;
        }
        if (on && this.clock == null) {
            long period = next.seconds() * TICKS;
            this.clock = this.plugin.getServer().getGlobalRegionScheduler()
                    .runAtFixedRate(this.plugin, task -> announce(), period, period);
        }
    }

    private void announce() {
        AnnouncementSettings current = this.settings;
        Collection<? extends Player> online = this.plugin.getServer().getOnlinePlayers();
        if (online.isEmpty() || current.announcements().isEmpty()) {
            return;
        }
        Announcement next = this.queue.next(current.announcements(), current.random());
        TagResolver count = Placeholder.unparsed("online", String.valueOf(online.size()));
        for (Player player : online) {
            // On the player's own thread, which is only another one on Folia: the placeholders of other
            // plugins read the player.
            if (Bukkit.isOwnedByCurrentRegion(player)) {
                deliver(player, next, count);
            } else {
                player.getScheduler().run(this.plugin, task -> deliver(player, next, count), null);
            }
        }
    }

    private void deliver(Player player, Announcement announcement, TagResolver count) {
        try {
            show(player, announcement, count);
        } catch (RuntimeException broken) {
            // A placeholder of another plugin that fails for one player does not keep it from the others.
            this.plugin.getSLF4JLogger().warn(Language.of("sistemas/anuncios.yml, {}: não foi possível mostrar para {}",
                    "systems/announcements.yml, {}: could not be shown to {}"),
                    announcement.id(), player.getName(), broken);
        }
    }

    private void show(Player player, Announcement announcement, TagResolver count) {
        Messages renderer = this.messages.get();
        TagResolver values = TagResolver.resolver(Placeholder.unparsed("player", player.getName()), count);
        if (announcement.chat() != null) {
            player.sendMessage(Links.clickable(renderer.render(player, announcement.chat(), values)));
        }
        if (!announcement.title().isEmpty() || !announcement.subtitle().isEmpty()) {
            Component title = renderer.render(player, announcement.title(), values);
            player.showTitle(Title.title(title, renderer.render(player, announcement.subtitle(), values)));
        }
        if (!announcement.actionbar().isEmpty()) {
            player.sendActionBar(renderer.render(player, announcement.actionbar(), values));
        }
        if (!announcement.sound().isEmpty()) {
            player.playSound(player.getLocation(), announcement.sound(), 1f, 1f);
        }
    }
}
