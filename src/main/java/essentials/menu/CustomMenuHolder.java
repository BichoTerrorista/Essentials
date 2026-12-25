package essentials.menu;

import essentials.message.Messages;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/** An open custom menu. */
final class CustomMenuHolder implements InventoryHolder {

    private static final MenuAction NOTHING = MenuAction.of("");

    private final Inventory inventory;
    private final Map<Integer, MenuButton> buttons = new HashMap<>();
    private boolean used;

    CustomMenuHolder(CustomMenu menu, Player viewer, Messages renderer) {
        this.inventory = Bukkit.createInventory(this, menu.size(), MenuButton.render(menu.title(), viewer, renderer));
        for (MenuButton button : menu.buttons()) {
            this.buttons.put(button.slot(), button);
            this.inventory.setItem(button.slot(), button.itemFor(viewer, renderer));
        }
    }

    /** @return what the button clicked does */
    MenuAction action(int slot, boolean right) {
        MenuButton button = this.buttons.get(slot);
        if (button == null) {
            return NOTHING;
        }
        return right ? button.right() : button.left();
    }

    /** @return true only for the first click that runs something: fast clicks do not run it twice */
    boolean use() {
        boolean first = !this.used;
        this.used = true;
        return first;
    }

    @Override
    public Inventory getInventory() {
        return this.inventory;
    }
}
