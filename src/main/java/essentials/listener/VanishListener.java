package essentials.listener;

import com.destroystokyo.paper.event.player.PlayerPickupExperienceEvent;
import com.destroystokyo.paper.event.server.PaperServerListPingEvent;
import essentials.command.vanish.VanishCommand;
import essentials.config.GeneralSettings;
import essentials.vanish.VanishService;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerPickupArrowEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.vehicle.VehicleDamageEvent;
import org.bukkit.event.world.GenericGameEvent;
import org.bukkit.inventory.EquipmentSlot;

/** Keeps vanished players from being noticed. */
public final class VanishListener implements Listener {

    private final VanishService vanish;
    private final VanishCommand command;
    private final Supplier<GeneralSettings> settings;
    /** Opens the inventory of the second player for the first one, if allowed. */
    private final BiConsumer<Player, Player> invsee;

    public VanishListener(VanishService vanish, VanishCommand command, Supplier<GeneralSettings> settings,
            BiConsumer<Player, Player> invsee) {
        this.vanish = vanish;
        this.command = command;
        this.settings = settings;
        this.invsee = invsee;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        this.vanish.restore(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        this.vanish.forget(event.getPlayer());
    }

    @EventHandler
    public void onAdvancement(PlayerAdvancementDoneEvent event) {
        if (this.vanish.isVanished(event.getPlayer())) {
            event.message(null);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        if (this.command.blocksChat() && this.vanish.isVanished(event.getPlayer())) {
            event.setCancelled(true);
            this.command.config().messages().send(event.getPlayer(), "chat-bloqueado");
        }
    }

    @EventHandler
    public void onServerPing(PaperServerListPingEvent event) {
        if (this.vanish.count() == 0) {
            return;
        }
        event.setNumPlayers(Math.max(0, event.getNumPlayers() - this.vanish.count()));
        event.getListedPlayers().removeIf(listed -> this.vanish.isVanished(listed.id()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        deny(event, event.getPlayer());
    }

    /** Containers, buttons, pressure plates, farmland and items used in the air. */
    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent event) {
        if (this.vanish.isVanished(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        if (!this.vanish.isVanished(player)) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND && event.getRightClicked() instanceof Player clicked
                && !this.settings.get().rules().vanishInteractDisabled()) {
            this.invsee.accept(player, clicked);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteractAtEntity(PlayerInteractAtEntityEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onArmorStand(PlayerArmorStandManipulateEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamageVehicle(VehicleDamageEvent event) {
        deny(event, event.getAttacker());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        deny(event, event.getEntity());
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickupArrow(PlayerPickupArrowEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickupExperience(PlayerPickupExperienceEvent event) {
        deny(event, event.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        deny(event, event.getDamager());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreakHanging(HangingBreakByEntityEvent event) {
        deny(event, event.getRemover());
    }

    @EventHandler(ignoreCancelled = true)
    public void onShoot(ProjectileLaunchEvent event) {
        Projectile projectile = event.getEntity();
        if (projectile.getShooter() instanceof Player shooter) {
            deny(event, shooter);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetEvent event) {
        deny(event, event.getTarget());
    }

    /** Sculk sensors and wardens listen to these. */
    @EventHandler(ignoreCancelled = true)
    public void onGameEvent(GenericGameEvent event) {
        deny(event, event.getEntity());
    }

    private void deny(Cancellable event, Entity cause) {
        if (cause instanceof Player player && this.vanish.isVanished(player)) {
            event.setCancelled(true);
        }
    }
}
