package essentials.listener;

import essentials.compat.Compat;
import essentials.config.GeneralSettings;
import essentials.config.RuleSettings;
import essentials.message.LegacyFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** Signs the lore of items renamed in an anvil. */
public final class ForgeListener implements Listener {

    public static final String PERMISSION = "essentials.forjado";

    private final Supplier<GeneralSettings> settings;
    private final NamespacedKey lineCount;

    public ForgeListener(JavaPlugin plugin, Supplier<GeneralSettings> settings) {
        this.settings = settings;
        this.lineCount = new NamespacedKey(plugin, "forjado_linhas");
    }

    @EventHandler
    public void onPrepare(PrepareAnvilEvent event) {
        RuleSettings rules = this.settings.get().rules();
        ItemStack result = event.getResult();
        ItemStack original = event.getInventory().getFirstItem();
        String renamed = event.getView().getRenameText();
        if (!rules.forgeEnabled() || result == null || result.isEmpty() || original == null
                || renamed == null || renamed.isBlank()
                || !(event.getView().getPlayer() instanceof Player player)
                || !player.hasPermission(PERMISSION)
                // Repairing without renaming must not sign the item.
                || renamed.equals(PlainTextComponentSerializer.plainText().serialize(Compat.itemName(original)))) {
            return;
        }

        ItemStack signed = result.clone();
        ItemMeta meta = signed.getItemMeta();
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        // Renaming again replaces the previous signature instead of stacking another one.
        int previous = meta.getPersistentDataContainer().getOrDefault(this.lineCount, PersistentDataType.INTEGER, 0);
        for (int i = 0; i < previous && !lore.isEmpty(); i++) {
            lore.removeLast();
        }
        for (String line : rules.forgeLore()) {
            lore.add(this.settings.get().messages()
                    .render(player, LegacyFormat.toMiniMessage(line), Placeholder.unparsed("player", player.getName()))
                    .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        }
        meta.lore(lore);
        meta.getPersistentDataContainer().set(this.lineCount, PersistentDataType.INTEGER, rules.forgeLore().size());
        signed.setItemMeta(meta);
        event.setResult(signed);
    }
}