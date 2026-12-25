package essentials.stack;

import essentials.config.GeneralSettings;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.persistence.PersistentDataType;

/** One mob that stands for several: the amount is kept in the mob itself, so it is saved with the chunk. */
public final class MobStackService {

    /** The one of the StackMobs plugin, so that the stacks it left in the world keep working. */
    private static final NamespacedKey AMOUNT = new NamespacedKey("stackmobs", "stack_amount");

    private final Supplier<StackSettings> stacks;
    private final Supplier<GeneralSettings> settings;

    public MobStackService(Supplier<StackSettings> stacks, Supplier<GeneralSettings> settings) {
        this.stacks = stacks;
        this.settings = settings;
    }

    /** @return the mobs in the stack; 0 when the entity is not one */
    public int amount(Entity entity) {
        return entity.getPersistentDataContainer().getOrDefault(AMOUNT, PersistentDataType.INTEGER, 0);
    }

    /** Makes the mob a stack. */
    public void apply(LivingEntity mob, int amount) {
        mob.setAI(this.stacks.get().mobs().ai());
        // Stacks must not vanish when nobody is around.
        mob.setPersistent(true);
        // What it picked up would be dropped when it dies.
        mob.setCanPickupItems(false);
        setAmount(mob, amount);
    }

    /** Brings a stack saved with other settings up to date; does nothing to other entities. */
    public void refresh(Entity entity) {
        int amount = amount(entity);
        if (amount > 0 && entity instanceof LivingEntity mob && !mob.isDead()) {
            apply(mob, amount);
        }
    }

    /** @return false when there is no stack nearby with room, and the mob has to start one */
    public boolean join(LivingEntity mob) {
        StackSettings.Mobs options = this.stacks.get().mobs();
        Location at = mob.getLocation();
        double radius = options.radius();
        // On Folia, what is too far belongs to another thread.
        if (!Bukkit.isOwnedByCurrentRegion(at, (int) Math.ceil(radius / 16))) {
            return false;
        }
        LivingEntity closest = null;
        double best = Double.MAX_VALUE;
        for (Entity near : at.getWorld().getNearbyEntities(at, radius, radius, radius,
                other -> other.getType() == mob.getType() && !other.equals(mob))) {
            if (near instanceof LivingEntity stack && !stack.isDead()) {
                int amount = amount(stack);
                double distance = stack.getLocation().distanceSquared(at);
                if (amount > 0 && amount < options.max() && distance < best) {
                    closest = stack;
                    best = distance;
                }
            }
        }
        if (closest == null) {
            return false;
        }
        setAmount(closest, amount(closest) + 1);
        return true;
    }

    private void setAmount(LivingEntity mob, int amount) {
        mob.getPersistentDataContainer().set(AMOUNT, PersistentDataType.INTEGER, amount);
        String hologram = this.stacks.get().mobs().hologram();
        mob.customName(hologram.isEmpty() ? null : this.settings.get().messages().render(null, hologram,
                Placeholder.unparsed("quantidade", Integer.toString(amount)),
                Placeholder.component("mob", Component.translatable(mob.getType().translationKey()))));
        mob.setCustomNameVisible(!hologram.isEmpty());
    }
}
