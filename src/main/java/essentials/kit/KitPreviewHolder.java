package essentials.kit;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/** The read-only menu of /verkit. */
public final class KitPreviewHolder implements InventoryHolder {

    private final Inventory menu;

    public KitPreviewHolder(Kit kit, Component title) {
        this.menu = Bukkit.createInventory(this, kit.menuSize(), title);
        kit.fill(this.menu);
    }

    @Override
    public Inventory getInventory() {
        return this.menu;
    }
}
