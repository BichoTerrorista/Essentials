package essentials.command.item;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.compat.Compat;
import essentials.config.Language;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /iteminfo}: what the item in the hand is made of. */
public final class ItemInfoCommand extends FeatureCommand {

    private static final String[] LINES = {"titulo", "material", "id", "data", "encantamentos", "nbttags", "flags"};

    public ItemInfoCommand(JavaPlugin plugin) {
        super(plugin, "iteminfo");
    }

    @Override
    protected String description() {
        return Language.of("Mostra as informações do item da sua mão", "Show information about the item in your hand");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            ItemStack item = player.getInventory().getItemInMainHand();
            if (item.isEmpty()) {
                config().messages().send(player, "sem-item");
                return 0;
            }
            show(player, item);
            return Command.SINGLE_SUCCESS;
        });
    }

    private void show(Player player, ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        List<String> enchantments = item.getEnchantments().entrySet().stream()
                .map(entry -> entry.getKey().getKey().getKey().toUpperCase(Locale.ROOT) + ":" + entry.getValue())
                .sorted()
                .toList();
        List<String> flags = meta.getItemFlags().stream().map(Enum::name).sorted().toList();
        // The custom model data: the number (or text) resource packs tell custom items apart by.
        String id = Compat.modelData().of(meta);
        int data = meta instanceof Damageable damageable ? damageable.getDamage() : 0;
        TagResolver values = TagResolver.resolver(
                Placeholder.unparsed("material", item.getType().name()),
                Placeholder.component("id", orNone(player, id)),
                Placeholder.unparsed("data", Integer.toString(data)),
                Placeholder.component("encantamentos", orNone(player, String.join(", ", enchantments))),
                Placeholder.component("nbttags", orNone(player, String.join(", ", tags(meta)))),
                Placeholder.component("flags", orNone(player, String.join(", ", flags))));
        for (String line : LINES) {
            config().messages().send(player, line, values);
        }
    }

    private Component orNone(Player player, String value) {
        return value.isEmpty()
                ? config().messages().component(player, "nenhum")
                : Component.text(value);
    }

    /** The plugin data of the item, plus the raw tags other (older) plugins wrote into it. */
    private static List<String> tags(ItemMeta meta) {
        Set<String> tags = new LinkedHashSet<>();
        meta.getPersistentDataContainer().getKeys().stream()
                .map(NamespacedKey::toString)
                .sorted()
                .forEach(tags::add);
        tags.addAll(customDataKeys(meta.getAsComponentString()));
        return new ArrayList<>(tags);
    }

    /**
     * Names of the tags in the {@code custom_data} component of an item written as text, such as
     * {@code [minecraft:custom_data={Stack:1,"a b":{c:2}}]}. Bukkit's own section is left out: it is
     * the persistent data, listed apart.
     */
    public static List<String> customDataKeys(String components) {
        int found = components == null ? -1 : components.indexOf("custom_data={");
        if (found < 0) {
            return List.of();
        }
        List<String> keys = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        int depth = 0;
        char quote = 0;
        for (int index = components.indexOf('{', found); index < components.length(); index++) {
            char current = components.charAt(index);
            if (quote != 0) {
                if (current == '\\' && index + 1 < components.length()) {
                    current = components.charAt(++index);
                } else if (current == quote) {
                    quote = 0;
                    continue;
                }
                if (depth == 1) {
                    word.append(current);
                }
            } else if (current == '"' || current == '\'') {
                quote = current;
            } else if (current == '{' || current == '[') {
                depth++;
            } else if (current == '}' || current == ']') {
                if (--depth == 0) {
                    break;
                }
            } else if (depth == 1 && current == ':') {
                String key = word.toString().trim();
                if (!key.equals("PublicBukkitValues")) {
                    keys.add(key);
                }
                word.setLength(0);
            } else if (depth == 1 && current == ',') {
                word.setLength(0);
            } else if (depth == 1) {
                word.append(current);
            }
        }
        return keys;
    }
}