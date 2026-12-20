package essentials.invsee;

import essentials.compat.Compat;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * The menu of /invsee. What it shows is only a copy: every change is made on the inventory of the
 * target itself, so nothing can be taken twice.
 */
public final class InvseeHolder implements InventoryHolder {

    public static final int SIZE = 54;
    /** Menu slot of the helmet; chestplate, leggings and boots follow. */
    public static final int ARMOR_START = 45;
    public static final int HEAD_SLOT = 49;

    private final Player target;
    private final boolean editable;
    private final Inventory menu;

    public InvseeHolder(Player target, boolean editable, Component title) {
        this.target = target;
        this.editable = editable;
        this.menu = Bukkit.createInventory(this, SIZE, title);
    }

    public Player target() {
        return this.target;
    }

    public boolean editable() {
        return this.editable;
    }

    @Override
    public Inventory getInventory() {
        return this.menu;
    }

    /** False once the target left, even if they are back: the old object holds a stale inventory. */
    public boolean stillValid() {
        return Bukkit.getPlayer(this.target.getUniqueId()) == this.target;
    }

    /** @return the slot of the target's inventory shown at this menu slot, or -1 */
    public static int targetSlot(int menuSlot) {
        if (menuSlot >= 0 && menuSlot < 36) {
            return menuSlot;
        }
        // The armor slots of a player inventory count up from the boots.
        return menuSlot >= ARMOR_START && menuSlot < ARMOR_START + 4 ? 39 - (menuSlot - ARMOR_START) : -1;
    }

    /** Whether the item may go in that menu slot: armor slots only take what can be worn there. */
    public static boolean fits(int menuSlot, ItemStack item) {
        if (menuSlot < ARMOR_START || item.isEmpty()) {
            return true;
        }
        EquipmentSlot wanted = switch (menuSlot - ARMOR_START) {
            case 0 -> EquipmentSlot.HEAD;
            case 1 -> EquipmentSlot.CHEST;
            case 2 -> EquipmentSlot.LEGS;
            default -> EquipmentSlot.FEET;
        };
        return Compat.wearables().fits(item, wanted);
    }

    /** Copies the target's inventory into the menu. */
    public void refresh() {
        for (int slot = 0; slot < SIZE; slot++) {
            int source = targetSlot(slot);
            if (source >= 0) {
                this.menu.setItem(slot, this.target.getInventory().getItem(source));
            }
        }
    }
}
