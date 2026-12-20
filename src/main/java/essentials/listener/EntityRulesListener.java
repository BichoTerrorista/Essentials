package essentials.listener;

import essentials.config.GeneralSettings;
import essentials.config.RuleSettings;
import java.util.function.Supplier;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByBlockEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerPortalEvent;

/** Rules about players, mobs and items on the ground. */
public final class EntityRulesListener implements Listener {

    private final Supplier<GeneralSettings> settings;

    public EntityRulesListener(Supplier<GeneralSettings> settings) {
        this.settings = settings;
    }

    private RuleSettings rules() {
        return this.settings.get().rules();
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        RuleSettings rules = rules();
        CreatureSpawnEvent.SpawnReason reason = event.getSpawnReason();
        boolean natural = reason == CreatureSpawnEvent.SpawnReason.NATURAL
                || reason == CreatureSpawnEvent.SpawnReason.PATROL;
        if (natural
                && rules.noNaturalMobs()
                && !RuleSettings.listed(rules.naturalMobsIgnoredWorlds(), event.getLocation().getWorld().getName())
                && !rules.naturalMobsAllowed().contains(event.getEntityType())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBed(PlayerBedEnterEvent event) {
        if (rules().blockBed()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        EntityDamageEvent.DamageCause cause = event.getCause();
        boolean explosion = cause == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION
                || cause == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION;
        if (explosion && event.getEntity() instanceof Item && rules().blockItemExplosion()) {
            event.setCancelled(true);
            return;
        }
        if (cause == EntityDamageEvent.DamageCause.CONTACT && rules().blockCactusDamage()
                && event instanceof EntityDamageByBlockEvent byBlock) {
            Block damager = byBlock.getDamager();
            if (damager != null && damager.getType() == Material.CACTUS) {
                event.setCancelled(true);
            }
        }
    }

    /** Players jumping on farmland. */
    @EventHandler
    public void onPhysical(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (event.getAction() == Action.PHYSICAL && block != null && block.getType() == Material.FARMLAND
                && rules().blockCropTrampling()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onSpawnerEgg(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || block == null || event.getItem() == null) {
            return;
        }
        boolean spawner = block.getType() == Material.SPAWNER || block.getType() == Material.TRIAL_SPAWNER;
        if (spawner && event.getItem().getType().name().endsWith("_SPAWN_EGG") && rules().blockSpawnerEgg()) {
            event.setCancelled(true);
        }
    }

    /** Mobs jumping on farmland. */
    @EventHandler(ignoreCancelled = true)
    public void onTrample(EntityInteractEvent event) {
        if (event.getBlock().getType() == Material.FARMLAND && rules().blockCropTrampling()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCombust(EntityCombustEvent event) {
        if (event.getEntity() instanceof Mob && rules().blockMobFire()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerPortal(PlayerPortalEvent event) {
        if (rules().blockPortalTeleport()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityPortal(EntityPortalEvent event) {
        if (rules().blockPortalTeleport()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player player
                && event.getFoodLevel() < player.getFoodLevel()
                && RuleSettings.listed(rules().noHungerWorlds(), player.getWorld().getName())) {
            event.setCancelled(true);
        }
    }
}
