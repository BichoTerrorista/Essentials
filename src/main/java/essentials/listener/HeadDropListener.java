package essentials.listener;

import essentials.config.GeneralSettings;
import essentials.config.RuleSettings;
import essentials.message.LegacyFormat;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

/** A player killed by another one may drop their head. */
public final class HeadDropListener implements Listener {

    private final Supplier<GeneralSettings> settings;

    public HeadDropListener(Supplier<GeneralSettings> settings) {
        this.settings = settings;
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        RuleSettings rules = this.settings.get().rules();
        Player victim = event.getPlayer();
        Player killer = victim.getKiller();
        if (!rules.headDropEnabled() || killer == null || killer.equals(victim)
                || ThreadLocalRandom.current().nextDouble(100) >= rules.headDropChance()) {
            return;
        }
        ItemStack head = ItemStack.of(Material.PLAYER_HEAD);
        head.editMeta(SkullMeta.class, meta -> {
            meta.setPlayerProfile(victim.getPlayerProfile());
            meta.displayName(text(rules.headName(), victim));
            meta.lore(rules.headLore().stream().map(line -> text(line, victim)).toList());
        });
        event.getDrops().add(head);
    }

    private Component text(String line, Player victim) {
        return this.settings.get().messages()
                .render(victim, LegacyFormat.toMiniMessage(line), Placeholder.unparsed("player", victim.getName()))
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }
}
