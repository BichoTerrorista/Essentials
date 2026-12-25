package essentials.listener;

import essentials.config.GeneralSettings;
import essentials.place.PlaceService;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

/** Sends players to the spawn on join, on death and when they fall into the void. */
public final class SpawnListener implements Listener {

    private final PlaceService places;
    private final Supplier<GeneralSettings> settings;
    /** Players already on their way back: they stay below the limit until the teleport is done. */
    private final Set<UUID> rescuing = ConcurrentHashMap.newKeySet();

    public SpawnListener(PlaceService places, Supplier<GeneralSettings> settings) {
        this.places = places;
        this.settings = settings;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onJoin(PlayerJoinEvent event) {
        if (this.settings.get().teleportOnJoin()) {
            spawnOf(event.getPlayer()).ifPresent(event.getPlayer()::teleportAsync);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        GeneralSettings general = this.settings.get();
        Player player = event.getPlayer();
        if (!general.antiVoid() || !event.hasChangedBlock() || event.getTo().getY() >= general.antiVoidMinY()
                || !this.rescuing.add(player.getUniqueId())) {
            return;
        }
        Location target = spawnOf(player).orElseGet(() -> player.getWorld().getSpawnLocation());
        player.teleportAsync(target).whenComplete((ok, failure) -> {
            this.rescuing.remove(player.getUniqueId());
            if (Boolean.TRUE.equals(ok)) {
                player.setFallDistance(0F);
                general.messages().send(player, "antivoid");
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.rescuing.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent event) {
        // The event also fires when leaving the End through the portal, which is not a death.
        if (this.settings.get().respawnAtSpawn()
                && event.getRespawnReason() == PlayerRespawnEvent.RespawnReason.DEATH) {
            spawnOf(event.getPlayer()).ifPresent(event::setRespawnLocation);
        }
    }

    private Optional<Location> spawnOf(Player player) {
        return this.places.location(this.places.spawnOf(player));
    }
}
