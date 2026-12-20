package essentials.light;

import essentials.storage.PlayerPrefs;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Infinite night vision. What the player chose with /luz is kept in the database, so it is
 * still respected after rejoining. Call only from the player's thread.
 */
public final class LightService {

    private static final String CHOICE = "luz";

    private final PlayerPrefs prefs;

    public LightService(PlayerPrefs prefs) {
        this.prefs = prefs;
    }

    public boolean isOn(Player player) {
        PotionEffect effect = player.getPotionEffect(PotionEffectType.NIGHT_VISION);
        return effect != null && effect.isInfinite();
    }

    /** @return true when the light ended up on */
    public boolean toggle(Player player) {
        boolean on = !isOn(player);
        this.prefs.set(player.getUniqueId(), CHOICE, on);
        if (on) {
            give(player);
        } else {
            player.removePotionEffect(PotionEffectType.NIGHT_VISION);
        }
        return on;
    }

    /** Puts the light back after a join or a respawn. */
    public void restore(Player player, boolean onByDefault) {
        Boolean chosen = this.prefs.get(player, CHOICE);
        if (chosen == null ? onByDefault : chosen) {
            give(player);
        }
    }

    private void give(Player player) {
        // No particles, but with the icon, which shows the duration as infinite.
        player.addPotionEffect(new PotionEffect(
                PotionEffectType.NIGHT_VISION, PotionEffect.INFINITE_DURATION, 0, false, false, true));
    }
}
