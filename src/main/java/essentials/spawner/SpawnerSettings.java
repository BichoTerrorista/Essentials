package essentials.spawner;

import essentials.message.LegacyFormat;
import essentials.message.MessageStyle;
import essentials.message.Messages;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.permissions.Permissible;

/** Immutable snapshot of sistemas/spawner.yml. */
public record SpawnerSettings(
        boolean customSkull,
        String url,
        Material material,
        boolean glow,
        List<String> lore,
        Messages item,
        boolean chanceOnBreak,
        List<Chance> chances,
        Map<EntityType, String> names,
        Map<EntityType, String> textures) {

    /** A tier of "chances": how likely the holder of the permission is to get the spawner back. */
    public record Chance(int order, String permission, double percent, Messages messages) {
    }

    /** Only the game's own texture server: clients refuse any other. */
    private static final Pattern TEXTURE =
            Pattern.compile("(?:https?://textures\\.minecraft\\.net/texture/)?([0-9a-fA-F]{32,70})");
    /** Names of older versions of the game, common in files made for them. */
    private static final Map<String, String> OLD_NAMES = Map.of(
            "MUSHROOM_COW", "MOOSHROOM",
            "SNOWMAN", "SNOW_GOLEM",
            "PIG_ZOMBIE", "ZOMBIFIED_PIGLIN");

    /**
     * @param bundled the file inside the plugin: a file written by an earlier version is never merged,
     *                so names and heads it does not list come from there
     */
    public static SpawnerSettings from(YamlConfiguration yaml, YamlConfiguration bundled, MessageStyle style) {
        List<Chance> chances = new ArrayList<>();
        ConfigurationSection tiers = yaml.getConfigurationSection("chances");
        if (tiers != null) {
            for (String tier : tiers.getKeys(false)) {
                if (!tiers.isConfigurationSection(tier)) {
                    continue; // "ativado" is the switch of the section, not a tier
                }
                String path = "chances." + tier + ".";
                chances.add(new Chance(
                        yaml.getInt(path + "ordem"),
                        yaml.getString(path + "permissao", "").trim(),
                        yaml.getDouble(path + "chance"),
                        Messages.from(yaml, path + "mensagem", style)));
            }
        }
        chances.sort(Comparator.comparingInt(Chance::order).reversed());
        Material material = Material.matchMaterial(yaml.getString("item.material", ""));
        return new SpawnerSettings(
                yaml.getBoolean("item.cabeca-personalizada"),
                yaml.getString("item.url", "{url}"),
                material == null || material.isAir() || !material.isItem() ? Material.SPAWNER : material,
                yaml.getBoolean("item.brilho"),
                yaml.getStringList("item.descricao").stream().map(LegacyFormat::toMiniMessage).toList(),
                Messages.from(yaml, "item", style),
                yaml.getBoolean("chances.ativado"),
                List.copyOf(chances),
                byType(bundled, yaml, "nomes"),
                byType(bundled, yaml, "urls"));
    }

    /** Reads "TYPE:value" lines, the server's over the bundled ones; unknown types are skipped. */
    private static Map<EntityType, String> byType(YamlConfiguration bundled, YamlConfiguration yaml, String path) {
        Map<EntityType, String> values = new EnumMap<>(EntityType.class);
        List<String> lines = new ArrayList<>(bundled.getStringList(path));
        lines.addAll(yaml.getStringList(path));
        for (String line : lines) {
            int colon = line.indexOf(':');
            if (colon > 0) {
                type(line.substring(0, colon))
                        .ifPresent(type -> values.put(type, line.substring(colon + 1).trim()));
            }
        }
        return values;
    }

    /** A mob that a spawner can spawn, by its game name. */
    public static Optional<EntityType> type(String name) {
        String key = name.trim().toUpperCase(Locale.ROOT);
        try {
            return Optional.of(EntityType.valueOf(OLD_NAMES.getOrDefault(key, key))).filter(SpawnerSettings::spawnable);
        } catch (IllegalArgumentException unknown) {
            return Optional.empty();
        }
    }

    public static boolean spawnable(EntityType type) {
        return type != EntityType.ARMOR_STAND && type != EntityType.PLAYER && type.isSpawnable() && type.isAlive();
    }

    /** Also takes the translated name of "nomes", such as "Vaca". */
    public Optional<EntityType> find(String name) {
        return type(name).or(() -> this.names.entrySet().stream()
                .filter(entry -> entry.getValue().equalsIgnoreCase(name.trim()))
                .map(Map.Entry::getKey)
                .findFirst());
    }

    public String name(EntityType type) {
        String translated = this.names.get(type);
        return translated != null ? translated : type.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    /** The texture code of the head of this mob, when the file has a usable one. */
    public Optional<String> texture(EntityType type) {
        String code = this.textures.get(type);
        if (!this.customSkull || code == null) {
            return Optional.empty();
        }
        Matcher matcher = TEXTURE.matcher(this.url.replace("{url}", code));
        return matcher.matches() ? Optional.of(matcher.group(1)) : Optional.empty();
    }

    /** The tier with the highest "ordem" among those the player has. */
    public Optional<Chance> chance(Permissible player) {
        return this.chances.stream()
                .filter(chance -> chance.permission().isEmpty() || player.hasPermission(chance.permission()))
                .findFirst();
    }
}
