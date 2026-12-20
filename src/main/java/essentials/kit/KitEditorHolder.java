package essentials.kit;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/** The menu where the items of a kit are set. */
public final class KitEditorHolder implements InventoryHolder {

    private final Player editor;
    private final Kit kit;
    private final Runnable saved;
    private final Runnable deleted;
    private final Inventory menu;

    KitEditorHolder(Player editor, Kit kit, Component title, Runnable saved, Runnable deleted) {
        this.editor = editor;
        this.kit = kit;
        this.saved = saved;
        this.deleted = deleted;
        this.menu = Bukkit.createInventory(this, kit.menuSize(), title);
        kit.fill(this.menu);
    }

    Player editor() {
        return this.editor;
    }

    Kit kit() {
        return this.kit;
    }

    void saved() {
        this.saved.run();
    }

    void deleted() {
        this.deleted.run();
    }

    @Override
    public Inventory getInventory() {
        return this.menu;
    }
}
