package essentials.listener;

import essentials.config.GeneralSettings;
import essentials.config.RuleSettings.EnchantLevelStyle;
import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareGrindstoneEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Writes enchantments in the lore, in place of the game's own lines: in numbers for every enchanted
 * item when the config asks for numbers, and otherwise only above level 10, where the game has no
 * name for the level and shows "enchantment.level.100".
 */
public final class EnchantLevelListener implements Listener {

    private static final int HIGHEST_NAMED_BY_THE_GAME = 10;
    private static final int[] VALUES = {100, 90, 50, 40, 10, 9, 5, 4, 1};
    private static final String[] NUMERALS = {"C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};

    private final Supplier<GeneralSettings> settings;
    /** How many lore lines at the top of the item are ours. */
    private final NamespacedKey lineCount;

    public EnchantLevelListener(JavaPlugin plugin, Supplier<GeneralSettings> settings) {
        this.settings = settings;
        this.lineCount = new NamespacedKey(plugin, "encantamento_linhas");
    }

    /** Rewrites the lines of the item to match its enchantments. @return whether the item changed */
    public boolean update(ItemStack item) {
        // Runs for every slot that changes: most items are told apart without copying their meta, which is slow.
        if (item == null || item.isEmpty() || !item.hasItemMeta() || !concerns(item)) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        removeLines(meta);
        writeLines(meta);
        if (meta.equals(item.getItemMeta())) {
            return false;
        }
        item.setItemMeta(meta);
        return true;
    }

    /** Takes our lines out, so that the lore can be edited by its own numbering. */
    public void clear(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (removeLines(meta)) {
            item.setItemMeta(meta);
        }
    }

    private boolean concerns(ItemStack item) {
        return item.getPersistentDataContainer().has(this.lineCount, PersistentDataType.INTEGER)
                || needsLines(item.getEnchantments())
                // Only the books keep theirs in another place.
                || item.getType() == Material.ENCHANTED_BOOK && needsLines(enchantments(item.getItemMeta()));
    }

    private boolean needsLines(Map<Enchantment, Integer> enchantments) {
        return switch (this.settings.get().rules().enchantLevelStyle()) {
            case OFF -> false;
            case NUMBER -> !enchantments.isEmpty();
            case ROMAN -> enchantments.values().stream().anyMatch(level -> level > HIGHEST_NAMED_BY_THE_GAME);
        };
    }

    private static Map<Enchantment, Integer> enchantments(ItemMeta meta) {
        Map<Enchantment, Integer> found = new LinkedHashMap<>(meta.getEnchants());
        if (meta instanceof EnchantmentStorageMeta book) {
            found.putAll(book.getStoredEnchants());
        }
        return found;
    }

    private boolean removeLines(ItemMeta meta) {
        Integer count = meta.getPersistentDataContainer().get(this.lineCount, PersistentDataType.INTEGER);
        if (count == null) {
            return false;
        }
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.subList(0, Math.min(count, lore.size())).clear();
        meta.lore(lore.isEmpty() ? null : lore);
        meta.removeItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_STORED_ENCHANTS);
        meta.getPersistentDataContainer().remove(this.lineCount);
        return true;
    }

    private void writeLines(ItemMeta meta) {
        EnchantLevelStyle style = this.settings.get().rules().enchantLevelStyle();
        Map<Enchantment, Integer> enchantments = enchantments(meta);
        // Enchantments somebody chose to hide stay hidden.
        if (meta.hasItemFlag(ItemFlag.HIDE_ENCHANTS) || meta.hasItemFlag(ItemFlag.HIDE_STORED_ENCHANTS)
                || !needsLines(enchantments)) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        enchantments.forEach((enchantment, level) -> lines.add(line(enchantment, level, style)));
        int count = lines.size();
        if (meta.lore() != null) {
            lines.addAll(meta.lore());
        }
        meta.lore(lines);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_STORED_ENCHANTS);
        meta.getPersistentDataContainer().set(this.lineCount, PersistentDataType.INTEGER, count);
    }

    private static Component line(Enchantment enchantment, int level, EnchantLevelStyle style) {
        boolean curse = enchantment.getKey().getKey().endsWith("_curse");
        Component line = Component.empty()
                .color(curse ? NamedTextColor.RED : NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false)
                .append(Component.translatable("enchantment." + enchantment.getKey().getNamespace() + "." + enchantment.getKey().getKey()));
        // Like the game, no numeral for an enchantment that only has one level.
        if (level == 1 && enchantment.getMaxLevel() == 1) {
            return line;
        }
        String written = style == EnchantLevelStyle.NUMBER ? Integer.toString(level) : roman(level);
        return line.append(Component.text(" " + written));
    }

    /** Levels go up to 255. */
    private static String roman(int level) {
        StringBuilder result = new StringBuilder();
        int rest = level;
        for (int i = 0; i < VALUES.length; i++) {
            while (rest >= VALUES[i]) {
                result.append(NUMERALS[i]);
                rest -= VALUES[i];
            }
        }
        return result.toString();
    }

    public void update(PlayerInventory inventory) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            update(inventory, slot);
        }
    }

    private void update(PlayerInventory inventory, int slot) {
        ItemStack item = inventory.getItem(slot);
        if (update(item)) {
            inventory.setItem(slot, item);
        }
    }

    /** Enchanting table, kits, /give, loot picked up: whatever reaches the inventory. */
    @EventHandler
    public void onSlotChange(PlayerInventorySlotChangeEvent event) {
        // Writing the item back raises this again, and the second time there is nothing to change.
        update(event.getPlayer().getInventory(), event.getSlot());
    }

    /** Items that were already there before the option was chosen. */
    @EventHandler(ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent event) {
        update(event.getPlayer().getInventory(), event.getNewSlot());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        update(event.getPlayer().getInventory());
    }

    // After the anvil signature, which also changes the result.
    @EventHandler(priority = EventPriority.HIGH)
    public void onAnvil(PrepareAnvilEvent event) {
        ItemStack result = event.getResult();
        if (result != null) {
            ItemStack updated = result.clone();
            if (update(updated)) {
                event.setResult(updated);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onGrindstone(PrepareGrindstoneEvent event) {
        ItemStack result = event.getResult();
        if (result != null) {
            ItemStack updated = result.clone();
            if (update(updated)) {
                event.setResult(updated);
            }
        }
    }
}
