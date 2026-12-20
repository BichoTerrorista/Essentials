package essentials.listener;

import essentials.compat.Compat;
import essentials.config.GeneralSettings;
import essentials.config.RuleSettings;
import essentials.message.LegacyFormat;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Join, quit and death announcements, in chat and in the action bar. An empty chat message
 * means no announcement at all, the vanilla one included.
 */
public final class AnnouncementListener implements Listener {

    private final Supplier<GeneralSettings> settings;
    /** Vanished players are never announced. */
    private final Predicate<Player> silent;

    public AnnouncementListener(Supplier<GeneralSettings> settings, Predicate<Player> silent) {
        this.settings = settings;
        this.silent = silent;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (this.silent.test(player)) {
            event.joinMessage(null);
            return;
        }
        RuleSettings rules = this.settings.get().rules();
        TagResolver name = Placeholder.unparsed("player", player.getName());
        event.joinMessage(rules.joinMessage().isEmpty() ? null : render(player, rules.joinMessage(), name));
        actionbar(player, rules.joinActionbar(), null, name);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        if (this.silent.test(player)) {
            event.quitMessage(null);
            return;
        }
        RuleSettings rules = this.settings.get().rules();
        TagResolver name = Placeholder.unparsed("player", player.getName());
        event.quitMessage(rules.quitMessage().isEmpty() ? null : render(player, rules.quitMessage(), name));
        actionbar(player, rules.quitActionbar(), player, name);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getPlayer();
        Player killer = victim.getKiller();
        if (this.silent.test(victim) || killer != null && this.silent.test(killer)) {
            event.deathMessage(null);
            return;
        }
        RuleSettings rules = this.settings.get().rules();
        boolean killed = killer != null && !killer.equals(victim);
        if (rules.deathMessage().isEmpty()) {
            event.deathMessage(null);
        }
        if (!killed) {
            // Other deaths keep the vanilla text, which says what happened.
            return;
        }

        ItemStack weapon = killer.getInventory().getItemInMainHand();
        Component item = weapon.isEmpty()
                ? render(killer, rules.emptyHandName())
                : Compat.itemName(weapon).hoverEvent(weapon);
        TagResolver[] values = {
            Placeholder.unparsed("matou", killer.getName()),
            Placeholder.unparsed("morreu", victim.getName()),
            Placeholder.component("item", item)
        };
        if (!rules.deathMessage().isEmpty()) {
            event.deathMessage(render(killer, rules.deathMessage(), values));
        }
        actionbar(killer, rules.deathActionbar(), null, values);
    }

    /** Placeholders of PlaceholderAPI refer to {@code subject}, the player being announced. */
    private Component render(Player subject, String template, TagResolver... values) {
        return this.settings.get().messages().render(subject, LegacyFormat.toMiniMessage(template), values);
    }

    private void actionbar(Player subject, String template, Player except, TagResolver... values) {
        if (template.isEmpty()) {
            return;
        }
        Component text = render(subject, template, values);
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!online.equals(except)) {
                online.sendActionBar(text);
            }
        }
    }
}