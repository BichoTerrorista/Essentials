package essentials.listener;

import essentials.config.GeneralSettings;
import java.util.function.Supplier;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Banned items and blocked recipes. Banned items are never taken away from anyone: they just
 * cannot be picked up, used, placed, taken from containers or crafted.
 */
public final class ItemRulesListener implements Listener {

    public static final String BAN_BYPASS = "essentials.banitem.bypass";
    public static final String CRAFT_BYPASS = "essentials.craft.bypass";

    private final Supplier<GeneralSettings> settings;

    public ItemRulesListener(Supplier<GeneralSettings> settings) {
        this.settings = settings;
    }

    private boolean banned(ItemStack item, HumanEntity who) {
        return item != null
                && this.settings.get().rules().bannedItems().contains(item.getType())
                && !who.hasPermission(BAN_BYPASS);
    }

    private boolean blockedRecipe(ItemStack result, HumanEntity who) {
        return result != null
                && this.settings.get().rules().blockedCrafts().contains(result.getType())
                && !who.hasPermission(CRAFT_BYPASS);
    }

    @EventHandler
    public void onUse(PlayerInteractEvent event) {
        if (banned(event.getItem(), event.getPlayer())) {
            event.setUseItemInHand(Event.Result.DENY);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (banned(event.getItemInHand(), event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (banned(event.getPlayer().getInventory().getItemInMainHand(), event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player
                && banned(player.getInventory().getItemInMainHand(), player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player && banned(event.getItem().getItemStack(), player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (event.getClickedInventory() != null
                && event.getClickedInventory().getType() != InventoryType.PLAYER
                && banned(event.getCurrentItem(), event.getWhoClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCreative(InventoryCreativeEvent event) {
        if (banned(event.getCursor(), event.getWhoClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        ItemStack result = event.getInventory().getResult();
        HumanEntity who = event.getView().getPlayer();
        if (blockedRecipe(result, who) || banned(result, who)) {
            event.getInventory().setResult(null);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        ItemStack result = event.getRecipe().getResult();
        if (blockedRecipe(result, event.getWhoClicked()) || banned(result, event.getWhoClicked())) {
            event.setCancelled(true);
        }
    }

    /** The crafter block has no player, so no permission can let it through. */
    @EventHandler(ignoreCancelled = true)
    public void onCrafterBlock(CrafterCraftEvent event) {
        var rules = this.settings.get().rules();
        var type = event.getResult().getType();
        if (rules.blockedCrafts().contains(type) || rules.bannedItems().contains(type)) {
            event.setCancelled(true);
        }
    }
}
