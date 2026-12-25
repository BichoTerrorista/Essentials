package essentials.listener;

import essentials.stack.DropMultiplier;
import essentials.stack.MobStackService;
import essentials.stack.StackSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockState;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Allay;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.EntityTransformEvent.TransformReason;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;

/** Mobs that come out of a spawner are stacked; natural ones are left alone. */
public final class MobStackListener implements Listener {

    private final MobStackService stacks;
    private final Supplier<StackSettings> settings;

    public MobStackListener(MobStackService stacks, Supplier<StackSettings> settings) {
        this.stacks = stacks;
        this.settings = settings;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (event.getSpawnReason() != SpawnReason.SPAWNER || !this.settings.get().mobs().enabled()) {
            return;
        }
        if (this.stacks.join(event.getEntity())) {
            event.setCancelled(true);
        } else {
            this.stacks.apply(event.getEntity(), 1);
        }
    }

    // Also with the option off: the stacks already in the world must not turn into a single mob.
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        LivingEntity dead = event.getEntity();
        int amount = this.stacks.amount(dead);
        if (amount <= 0) {
            return;
        }
        dead.customName(null);
        dead.setCustomNameVisible(false);
        EntityDamageEvent damage = dead.getLastDamageCause();
        if (damage != null && (damage.getCause() == DamageCause.KILL || damage.getCause() == DamageCause.VOID)) {
            // Removed on purpose, or out of the world: the rest goes along.
            return;
        }
        Location location = dead.getLocation();
        int kills = holdsItems(dead) ? 1 : Math.clamp(spawners(location.getChunk(), dead.getType()), 1, amount);
        if (kills > 1) {
            multiply(event, kills);
        }
        if (amount > kills) {
            respawn(dead, location, amount - kills);
        }
    }

    /** Mobs keep AI and name in their saved data, so chunks saved under other settings are updated. */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        event.getEntities().forEach(this.stacks::refresh);
    }

    /** With the AI on a mob can turn into another one (zombie into drowned): the stack goes along. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTransform(EntityTransformEvent event) {
        int amount = this.stacks.amount(event.getEntity());
        // A slime splits after dying, when the rest of its stack was already respawned.
        if (amount > 0 && event.getTransformReason() != TransformReason.SPLIT
                && event.getTransformedEntity() instanceof LivingEntity result) {
            this.stacks.apply(result, amount);
        }
    }

    private int spawners(Chunk chunk, EntityType type) {
        boolean sameType = this.settings.get().mobs().sameTypeOnly();
        int total = 0;
        for (BlockState state : chunk.getTileEntities(block -> block.getType() == Material.SPAWNER, false)) {
            if (state instanceof CreatureSpawner spawner && (!sameType || spawner.getSpawnedType() == type)) {
                total++;
            }
        }
        return total;
    }

    /** Mobs that drop what a player or the world gave them, which would be duplicated. */
    private static boolean holdsItems(LivingEntity mob) {
        return mob instanceof AbstractHorse || mob instanceof Allay
                || mob instanceof Enderman enderman && enderman.getCarriedBlock() != null;
    }

    private static void multiply(EntityDeathEvent event, int kills) {
        List<ItemStack> once = new ArrayList<>();
        List<ItemStack> repeated = new ArrayList<>();
        for (ItemStack drop : event.getDrops()) {
            // Weapons, armor and saddles were on this mob only.
            boolean single = drop.getMaxStackSize() == 1 || worn(event.getEntity().getEquipment(), drop);
            (single ? once : repeated).add(drop);
        }
        once.addAll(DropMultiplier.multiply(repeated, kills));
        event.getDrops().clear();
        event.getDrops().addAll(once);
        event.setDroppedExp(event.getDroppedExp() * kills);
    }

    private static boolean worn(EntityEquipment equipment, ItemStack drop) {
        if (equipment == null) {
            return false;
        }
        if (drop.isSimilar(equipment.getItemInMainHand()) || drop.isSimilar(equipment.getItemInOffHand())) {
            return true;
        }
        for (ItemStack armor : equipment.getArmorContents()) {
            if (drop.isSimilar(armor)) {
                return true;
            }
        }
        return false;
    }

    /** The dying mob cannot keep the stack, so a new mob of the same type carries what is left. */
    private void respawn(LivingEntity dead, Location location, int remaining) {
        location.getWorld().spawnEntity(location, dead.getType(), SpawnReason.CUSTOM, entity -> {
            if (entity instanceof LivingEntity mob) {
                if (dead instanceof Ageable old && !old.isAdult() && mob instanceof Ageable young) {
                    young.setBaby();
                }
                this.stacks.apply(mob, remaining);
            }
        });
    }
}
