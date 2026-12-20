package essentials.kit;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.inventory.ItemStack;

/**
 * One file of the "kits" folder.
 *
 * @param name       the file name without ".yml"
 * @param display    name shown to players, with {@code &} color codes
 * @param permission needed to claim it; empty means everyone
 * @param delay      seconds between two claims of the same player
 * @param created    when the kit was made with /createkit (0 for files written by hand), so that
 *                   claims of a deleted kit of the same name do not count
 */
public record Kit(String name, String display, String permission, long delay, long created, List<ItemStack> items) {

    private static final LegacyComponentSerializer LEGACY =
            LegacyComponentSerializer.builder().character('&').hexColors().build();

    public Component displayName() {
        return LEGACY.deserialize(this.display);
    }

    public Kit withDisplay(String value) {
        return new Kit(this.name, value, this.permission, this.delay, this.created, this.items);
    }

    public Kit withDelay(long value) {
        return new Kit(this.name, this.display, this.permission, value, this.created, this.items);
    }

    public Kit withItems(List<ItemStack> value) {
        return new Kit(this.name, this.display, this.permission, this.delay, this.created, value);
    }

    /** Menu size for the items: four rows, or more for a longer hand-written list. */
    int menuSize() {
        return Math.clamp((this.items.size() + 8) / 9 * 9, KitService.SIZE, 54);
    }

    /** Fills a menu with copies of the items, in order. */
    void fill(org.bukkit.inventory.Inventory menu) {
        for (int slot = 0; slot < Math.min(this.items.size(), menu.getSize()); slot++) {
            menu.setItem(slot, this.items.get(slot).clone());
        }
    }
}
