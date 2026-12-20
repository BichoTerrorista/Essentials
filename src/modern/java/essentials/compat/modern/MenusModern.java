package essentials.compat.modern;

import essentials.compat.Compat;
import org.bukkit.entity.Player;
import org.bukkit.inventory.MenuType;

public final class MenusModern implements Compat.Menus {

    @Override
    public void crafting(Player player) {
        // The location is what makes the game give the items back when the menu closes.
        MenuType.CRAFTING.builder().location(player.getLocation()).checkReachable(false).build(player).open();
    }

    @Override
    public void anvil(Player player) {
        MenuType.ANVIL.builder().location(player.getLocation()).checkReachable(false).build(player).open();
    }
}