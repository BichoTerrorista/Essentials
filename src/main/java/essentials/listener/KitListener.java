package essentials.listener;

import essentials.kit.KitEditorHolder;
import essentials.kit.KitPreviewHolder;
import essentials.kit.KitService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

/** Keeps the preview of a kit untouchable and saves the editing menu when it closes. */
public final class KitListener implements Listener {

    private final KitService kits;

    public KitListener(KitService kits) {
        this.kits = kits;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof KitPreviewHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof KitPreviewHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder(false) instanceof KitEditorHolder editor) {
            this.kits.closeEditor(editor);
        }
    }
}
