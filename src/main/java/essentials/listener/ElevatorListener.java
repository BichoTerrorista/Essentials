package essentials.listener;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import essentials.config.ElevatorSettings;
import essentials.config.GeneralSettings;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.plugin.Plugin;

/**
 * Blocks one above the other that work as an elevator: jumping goes up a floor, sneaking goes down
 * one. The bar with the floor is only shown where there is another floor to go to.
 */
public final class ElevatorListener implements Listener {

    /** A bar being shown, and the block it is about. */
    private record Shown(BossBar bar, UUID world, int x, int y, int z) {

        /** On the block or jumping on it. */
        boolean covers(Location location) {
            int above = location.getBlockY() - this.y;
            return above >= 1 && above <= 2 && location.getBlockX() == this.x && location.getBlockZ() == this.z
                    && location.getWorld().getUID().equals(this.world);
        }
    }

    private record Floors(int current, int total) {
    }

    private final Plugin plugin;
    private final Supplier<GeneralSettings> settings;
    // Concurrent: on Folia each region has its own thread.
    private final Map<UUID, Shown> bars = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastTrips = new ConcurrentHashMap<>();

    public ElevatorListener(Plugin plugin, Supplier<GeneralSettings> settings) {
        this.plugin = plugin;
        this.settings = settings;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedBlock()) {
            return;
        }
        ElevatorSettings elevator = this.settings.get().elevator();
        if (!elevator.enabled()) {
            return;
        }
        Player player = event.getPlayer();
        Shown shown = this.bars.get(player.getUniqueId());
        if (shown != null && shown.covers(event.getTo())) {
            return;
        }
        Block floor = floorUnder(event.getTo(), elevator);
        if (floor == null) {
            if (shown != null) {
                hide(player);
            }
            return;
        }
        show(player, floor, elevator);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onJump(PlayerJumpEvent event) {
        travel(event.getPlayer(), event.getFrom(), true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSneak(PlayerToggleSneakEvent event) {
        if (event.isSneaking()) {
            travel(event.getPlayer(), event.getPlayer().getLocation(), false);
        }
    }

    /** By other means than walking; a trip shows the bar again afterwards. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        hide(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        hide(event.getPlayer());
        this.lastTrips.remove(event.getPlayer().getUniqueId());
    }

    /** The options changed or the plugin is stopping. */
    public void hideAll() {
        this.plugin.getServer().getOnlinePlayers().forEach(this::hide);
    }

    private void hide(Player player) {
        Shown shown = this.bars.remove(player.getUniqueId());
        if (shown != null) {
            player.hideBossBar(shown.bar());
        }
    }

    private void show(Player player, Block floor, ElevatorSettings elevator) {
        hide(player);
        if (elevator.bar().isEmpty()) {
            return;
        }
        Floors floors = floors(floor, elevator);
        if (floors.total() < 2) {
            return;
        }
        BossBar bar = BossBar.bossBar(render(player, elevator.bar(), floors), 1f, elevator.barColor(), BossBar.Overlay.PROGRESS);
        this.bars.put(player.getUniqueId(),
                new Shown(bar, floor.getWorld().getUID(), floor.getX(), floor.getY(), floor.getZ()));
        player.showBossBar(bar);
    }

    private void travel(Player player, Location from, boolean up) {
        ElevatorSettings elevator = this.settings.get().elevator();
        if (!elevator.enabled() || player.isFlying() || player.isInsideVehicle()
                || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        Block floor = floorUnder(from, elevator);
        if (floor == null) {
            return;
        }
        long now = System.currentTimeMillis();
        Long last = this.lastTrips.get(player.getUniqueId());
        if (last != null && now - last < elevator.cooldown()) {
            return;
        }
        Block target = next(floor, up, elevator);
        if (target == null) {
            return;
        }
        this.lastTrips.put(player.getUniqueId(), now);
        // On the next tick: the server is still handling the movement that made the player jump.
        player.getScheduler().run(this.plugin, task -> go(player, target, up, elevator), null);
    }

    private void go(Player player, Block target, boolean up, ElevatorSettings elevator) {
        Location to = new Location(target.getWorld(), target.getX() + 0.5, target.getY() + 1, target.getZ() + 0.5,
                player.getYaw(), player.getPitch());
        // Not as PLUGIN, which /back would take for a place to return to.
        player.teleportAsync(to, PlayerTeleportEvent.TeleportCause.UNKNOWN).thenAccept(done -> {
            if (done) {
                arrive(player, target, up, elevator);
            }
        });
    }

    private void arrive(Player player, Block floor, boolean up, ElevatorSettings elevator) {
        if (!elevator.sound().isEmpty()) {
            player.playSound(player.getLocation(), elevator.sound(), 0.8f, up ? 1.5f : 0.8f);
        }
        ElevatorSettings.Heading heading = up ? elevator.up() : elevator.down();
        if (!heading.isEmpty()) {
            Floors floors = floors(floor, elevator);
            player.showTitle(Title.title(render(player, heading.title(), floors),
                    render(player, heading.subtitle(), floors)));
        }
        show(player, floor, elevator);
    }

    private Component render(Player player, String text, Floors floors) {
        return this.settings.get().messages().render(player, text, TagResolver.resolver(
                Placeholder.unparsed("andar", Integer.toString(floors.current())),
                Placeholder.unparsed("total", Integer.toString(floors.total()))));
    }

    /** @return the elevator block the feet are on, or null */
    private static Block floorUnder(Location feet, ElevatorSettings elevator) {
        World world = feet.getWorld();
        int y = feet.getBlockY() - 1;
        if (y < world.getMinHeight() || y >= world.getMaxHeight()
                || world.getType(feet.getBlockX(), y, feet.getBlockZ()) != elevator.block()) {
            return null;
        }
        return world.getBlockAt(feet.getBlockX(), y, feet.getBlockZ());
    }

    /** Counts what can be reached floor by floor, so a column is only read as far as it is used. */
    private static Floors floors(Block floor, ElevatorSettings elevator) {
        int below = 0;
        for (Block block = next(floor, false, elevator); block != null; block = next(block, false, elevator)) {
            below++;
        }
        int above = 0;
        for (Block block = next(floor, true, elevator); block != null; block = next(block, true, elevator)) {
            above++;
        }
        return new Floors(below + 1, below + 1 + above);
    }

    /** @return the closest floor with room for a player on it, or null */
    private static Block next(Block from, boolean up, ElevatorSettings elevator) {
        World world = from.getWorld();
        int x = from.getX();
        int z = from.getZ();
        int step = up ? 1 : -1;
        for (int i = 1; i <= elevator.distance(); i++) {
            int y = from.getY() + i * step;
            if (y < world.getMinHeight() || y >= world.getMaxHeight()) {
                return null;
            }
            if (world.getType(x, y, z) == elevator.block() && free(world, x, y + 1, z) && free(world, x, y + 2, z)) {
                return world.getBlockAt(x, y, z);
            }
        }
        return null;
    }

    private static boolean free(World world, int x, int y, int z) {
        return y >= world.getMaxHeight() || world.getType(x, y, z).isAir();
    }
}
