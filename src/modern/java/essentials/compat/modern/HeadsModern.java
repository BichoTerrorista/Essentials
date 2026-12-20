package essentials.compat.modern;

import com.destroystokyo.paper.profile.PlayerProfile;
import essentials.compat.Compat;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

public final class HeadsModern implements Compat.Heads {

    @Override
    public boolean supported() {
        return true;
    }

    @Override
    public void dress(ItemStack item, PlayerProfile profile) {
        item.setData(DataComponentTypes.ITEM_MODEL, Material.PLAYER_HEAD.getKey());
        item.setData(DataComponentTypes.PROFILE, ResolvableProfile.resolvableProfile(profile));
    }
}