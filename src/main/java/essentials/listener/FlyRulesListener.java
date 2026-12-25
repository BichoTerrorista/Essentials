package essentials.listener;

import essentials.config.GeneralSettings;
import essentials.config.ServerSettings;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.plugin.Plugin;

/** Worlds and regions where survival players may not fly. */
public final class FlyRulesListener implements Listener {

    private static final String BYPASS = "essentials.fly.bypass";
    private static final long SAFE_FALL_MILLIS = 10_000;

    private final Plugin plugin;
    private final Supplier<GeneralSettings> settings;
    private final Function<Location, Set<String>> regions;
    private final Consumer<Player> refused;
    /** Players taken out of the air, whose landing must not hurt. */
    private final Map<UUID, Long> falling = new ConcurrentHashMap<>();

    public FlyRulesListener(Plugin plugin, Supplier<GeneralSettings> settings,
            Function<Location, Set<String>> regions, Consumer<Player> refused) {
        this.plugin = plugin;
        this.settings = settings;
        this.regions = regions;
        this.refused = refused;
    }

    /** Most of this runs on every block a flying player crosses: nothing to look at when no rule is set. */
    private boolean unused() {
        ServerSettings server = this.settings.get().server();
        return server.noFlyWorlds().isEmpty() && server.noFlyRegions().isEmpty();
    }

    public boolean forbidden(Player player, Location location) {
        if (unused()) {
            return false;
        }
        GameMode mode = player.getGameMode();
        if (mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR || player.hasPermission(BYPASS)) {
            return false;
        }
        ServerSettings server = this.settings.get().server();
        if (server.noFlyWorlds().contains(location.getWorld().getName().toLowerCase(Locale.ROOT))) {
            return true;
        }
        return !server.noFlyRegions().isEmpty()
                && this.regions.apply(location).stream().anyMatch(server.noFlyRegions()::contains);
    }

    private void ground(Player player, Location location) {
        if (!player.getAllowFlight() || !forbidden(player, location)) {
            return;
        }
        if (player.isFlying()) {
            this.falling.put(player.getUniqueId(), System.currentTimeMillis() + SAFE_FALL_MILLIS);
        }
        player.setFlying(false);
        player.setAllowFlight(false);
        this.refused.accept(player);
    }

    /** One tick later: the player is by then where the event is taking them. */
    private void groundSoon(Player player) {
        if (unused()) {
            return;
        }
        player.getScheduler().runDelayed(this.plugin, task -> ground(player, player.getLocation()), () -> { }, 1);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onToggle(PlayerToggleFlightEvent event) {
        if (event.isFlying() && forbidden(event.getPlayer(), event.getPlayer().getLocation())) {
            event.setCancelled(true);
            ground(event.getPlayer(), event.getPlayer().getLocation());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event.hasChangedBlock() && event.getPlayer().getAllowFlight()) {
            ground(event.getPlayer(), event.getTo());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        groundSoon(event.getPlayer());
    }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent event) {
        groundSoon(event.getPlayer());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        groundSoon(event.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onFall(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL && event.getEntity() instanceof Player player) {
            Long until = this.falling.remove(player.getUniqueId());
            if (until != null && until >= System.currentTimeMillis()) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.falling.remove(event.getPlayer().getUniqueId());
    }
}
