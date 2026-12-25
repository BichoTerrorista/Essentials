package essentials.listener;

import essentials.config.Language;
import essentials.config.GeneralSettings;
import essentials.config.ServerSettings;
import essentials.hook.Money;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

/** "perda-ao-morrer": dying costs a share of the player's money. */
public final class DeathLossListener implements Listener {

    private final Supplier<GeneralSettings> settings;
    private final Supplier<Optional<Money>> economy;

    public DeathLossListener(Supplier<GeneralSettings> settings, Supplier<Optional<Money>> economy) {
        this.settings = settings;
        this.economy = economy;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        ServerSettings.DeathLoss loss = this.settings.get().server().deathLoss();
        if (!loss.enabled()) {
            return;
        }
        Player player = event.getPlayer();
        Optional<ServerSettings.Tier> tier = loss.tiers().stream()
                .filter(one -> one.permission().isEmpty() || player.hasPermission(one.permission()))
                .findFirst();
        Optional<Money> money = this.economy.get();
        if (tier.isEmpty() || money.isEmpty()) {
            return;
        }
        double amount = amount(money.get().balance(player), tier.get().percent(), loss.maximum());
        if (amount <= 0 || !money.get().withdraw(player, amount) || tier.get().message().isEmpty()) {
            return;
        }
        NumberFormat format = NumberFormat.getNumberInstance(Locale.forLanguageTag(Language.current().code()));
        format.setMaximumFractionDigits(2);
        player.sendMessage(this.settings.get().messages()
                .render(player, tier.get().message(), Placeholder.unparsed("amount", format.format(amount))));
    }

    /** Cents are rounded down; a maximum of 0 is no maximum. */
    static double amount(double balance, double percent, double maximum) {
        double share = BigDecimal.valueOf(Math.max(0, balance)).multiply(BigDecimal.valueOf(percent))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.DOWN).doubleValue();
        return maximum > 0 ? Math.min(share, maximum) : share;
    }
}
