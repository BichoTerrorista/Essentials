package essentials.menu;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.google.common.collect.ImmutableMultimap;
import essentials.config.Language;
import essentials.message.Messages;
import java.net.MalformedURLException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerTextures;
import org.slf4j.Logger;

/** Turns a file of "personalizados/menus" into a menu. A button with a mistake is left out, with a warning. */
final class MenuReader {

    private static final Pattern VALID_COMMAND = Pattern.compile("[a-z0-9_-]+");
    /** Only the game's own texture server: clients refuse any other. */
    private static final Pattern TEXTURE =
            Pattern.compile("(?:https?://textures\\.minecraft\\.net/texture/)?([0-9a-fA-F]{32,70})");

    private final String file;
    private final Messages renderer;
    private final Logger logger;

    MenuReader(String file, Messages renderer, Logger logger) {
        this.file = file;
        this.renderer = renderer;
        this.logger = logger;
    }

    CustomMenu read(YamlConfiguration yaml) {
        List<String> commands = Arrays.stream(yaml.getString("comando", "").split("\\|"))
                .map(name -> name.trim().toLowerCase(Locale.ROOT))
                .filter(name -> !name.isEmpty())
                .filter(name -> {
                    boolean valid = VALID_COMMAND.matcher(name).matches();
                    if (!valid) {
                        this.logger.warn(Language.of("personalizados/menus/{}: comando inválido '{}' ignorado.",
                    "custom/menus/{}: ignoring invalid command '{}'."), this.file, name);
                    }
                    return valid;
                })
                .distinct()
                .toList();

        int wanted = yaml.getInt("tamanho", 27);
        int size = Math.clamp((wanted + 8) / 9 * 9, 9, 54);
        if (size != wanted) {
            this.logger.warn(Language.of("personalizados/menus/{}: tamanho {} não é possível, usando {}.",
                    "custom/menus/{}: size {} is not possible, using {}."), this.file, wanted, size);
        }

        List<MenuButton> buttons = new ArrayList<>();
        ConfigurationSection facing = yaml.getConfigurationSection("itens");
        if (facing != null) {
            for (String key : facing.getKeys(false)) {
                ConfigurationSection section = facing.getConfigurationSection(key);
                MenuButton button = section == null ? null : button(section, size);
                if (button != null) {
                    buttons.add(button);
                }
            }
        }
        return new CustomMenu(this.file, commands, yaml.getString("permissao", "").trim(),
                MenuButton.toTemplate(yaml.getString("titulo", "")), size, List.copyOf(buttons));
    }

    private MenuButton button(ConfigurationSection section, int size) {
        int slot = section.getInt("slot", -1);
        if (slot < 0 || slot >= size) {
            this.logger.warn(Language.of("personalizados/menus/{}: '{}' ignorado, slot precisa ser de 0 a {}.",
                    "custom/menus/{}: '{}' ignored, slot must be from 0 to {}."),
                    this.file, section.getName(), size - 1);
            return null;
        }
        String material = section.getString("material", "").trim();
        ItemStack item = icon(material);
        if (item == null) {
            this.logger.warn(Language.of("personalizados/menus/{}: '{}' ignorado, material desconhecido '{}'.",
                    "custom/menus/{}: '{}' ignored, unknown material '{}'."),
                    this.file, section.getName(), material);
            return null;
        }
        boolean glow = section.getBoolean("brilho");
        item.editMeta(meta -> {
            // Without this a tool lists its damage and speed below the text of the menu.
            meta.setAttributeModifiers(ImmutableMultimap.of());
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
            if (glow) {
                meta.setEnchantmentGlintOverride(true);
            }
        });
        return MenuButton.of(slot, MenuAction.of(section.getString("clique-esquerdo", "")),
                MenuAction.of(section.getString("clique-direito", "")), item,
                section.getString("nome", ""), section.getStringList("descricao"), this.renderer);
    }

    /** @return the item of a material name or of a head texture, or {@code null} when it is neither */
    private static ItemStack icon(String material) {
        Matcher texture = TEXTURE.matcher(material);
        if (!texture.matches()) {
            Material found = Material.matchMaterial(material);
            return found == null || !found.isItem() || found.isAir() ? null : ItemStack.of(found);
        }
        String code = texture.group(1);
        PlayerProfile profile = Bukkit.createProfile(UUID.nameUUIDFromBytes(code.getBytes(StandardCharsets.UTF_8)));
        PlayerTextures textures = profile.getTextures();
        try {
            textures.setSkin(URI.create("http://textures.minecraft.net/texture/" + code).toURL());
        } catch (MalformedURLException impossible) {
            return null;
        }
        profile.setTextures(textures);
        ItemStack head = ItemStack.of(Material.PLAYER_HEAD);
        head.editMeta(SkullMeta.class, meta -> meta.setPlayerProfile(profile));
        return head;
    }
}
