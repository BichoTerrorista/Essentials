package essentials.compat.modern;

import essentials.compat.Compat;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Equippable;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class WearablesModern implements Compat.Wearables {

    @Override
    public boolean fits(ItemStack item, EquipmentSlot slot) {
        // The component also covers heads, pumpkins and custom wearable items.
        Equippable wearable = item.getData(DataComponentTypes.EQUIPPABLE);
        return wearable != null && wearable.slot() == slot;
    }
}