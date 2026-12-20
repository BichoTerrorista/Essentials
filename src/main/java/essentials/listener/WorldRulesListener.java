package essentials.listener;

import com.destroystokyo.paper.event.block.AnvilDamagedEvent;
import essentials.compat.Compat;
import essentials.config.GeneralSettings;
import essentials.config.RuleSettings;
import java.util.function.Supplier;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.FallingBlock;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockRedstoneEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.weather.ThunderChangeEvent;
import org.bukkit.event.weather.WeatherChangeEvent;
import org.bukkit.event.world.PortalCreateEvent;
import org.bukkit.event.world.WorldLoadEvent;

/** Rules about blocks and the environment. */
public final class WorldRulesListener implements Listener {

    private final Supplier<GeneralSettings> settings;

    public WorldRulesListener(Supplier<GeneralSettings> settings) {
        this.settings = settings;
    }

    private RuleSettings rules() {
        return this.settings.get().rules();
    }

    /** Game rules and weather are state of each world; config.yml decides them. */
    public void apply(World world) {
        GeneralSettings current = this.settings.get();
        Compat.rules().apply(world, current.noRespawnScreen(), !current.rules().noDayCycle());
        if (current.rules().noRain()) {
            world.setStorm(false);
            world.setThundering(false);
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        apply(event.getWorld());
    }

    @EventHandler(ignoreCancelled = true)
    public void onAnvilDamaged(AnvilDamagedEvent event) {
        if (rules().infiniteAnvil()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onWeather(WeatherChangeEvent event) {
        if (rules().noRain() && event.toWeatherState()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onThunder(ThunderChangeEvent event) {
        if (rules().noRain() && event.toThunderState()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFade(BlockFadeEvent event) {
        Material type = event.getBlock().getType();
        if (rules().noMelting() && (type == Material.ICE || type == Material.SNOW || type == Material.SNOW_BLOCK)) {
            event.setCancelled(true);
        }
    }

    /** A block about to start falling turns into air; landing is left alone. */
    @EventHandler(ignoreCancelled = true)
    public void onFall(EntityChangeBlockEvent event) {
        if (!(event.getEntity() instanceof FallingBlock) || event.getTo() != Material.AIR) {
            return;
        }
        Block block = event.getBlock();
        if (keepsStill(block.getType())) {
            event.setCancelled(true);
            // Tells the clients the block is still there.
            block.getState().update(false, false);
        }
    }

    private boolean keepsStill(Material type) {
        return switch (type) {
            case SAND, RED_SAND, GRAVEL, SUSPICIOUS_SAND, SUSPICIOUS_GRAVEL -> rules().noSandFall();
            default -> rules().noAnvilFall() && Tag.ANVIL.isTagged(type);
        };
    }

    @EventHandler(ignoreCancelled = true)
    public void onLeavesDecay(LeavesDecayEvent event) {
        if (rules().noLeafDecay()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFlow(BlockFromToEvent event) {
        // The only non-liquid that fires this event is the dragon egg teleporting.
        if (rules().noLiquidFlow() && event.getBlock().getType() != Material.DRAGON_EGG) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent event) {
        if (rules().noFireSpread() && Tag.FIRE.isTagged(event.getSource().getType())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent event) {
        if (rules().noFireSpread() && event.getCause() == BlockIgniteEvent.IgniteCause.SPREAD) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        if (rules().noFireSpread()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPortalCreate(PortalCreateEvent event) {
        if (rules().blockPortalCreation()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onRedstone(BlockRedstoneEvent event) {
        if (RuleSettings.listed(rules().noRedstoneWorlds(), event.getBlock().getWorld().getName())) {
            event.setNewCurrent(0);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPiston(BlockPistonExtendEvent event) {
        if (RuleSettings.listed(rules().noRedstoneWorlds(), event.getBlock().getWorld().getName())) {
            event.setCancelled(true);
        }
    }
}