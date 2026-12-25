package essentials.message;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

/**
 * Immutable set of the messages of one YAML file. Player input must be passed with
 * {@link Placeholder#unparsed(String, String)} so it cannot inject formatting.
 *
 * <p>External placeholders are only looked up in the text written by the admin, and their values
 * are inserted as ready-made components, so a value can carry colors but never MiniMessage tags.
 */
public final class Messages {

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    private static final Pattern EXTERNAL = Pattern.compile("%[A-Za-z0-9-]+_[^%<>]+%");
    private static final Pattern AMPERSAND_CODE = Pattern.compile("&(?=[0-9a-fk-orA-FK-OR])");
    private static final Pattern AMPERSAND_HEX = Pattern.compile("&#([0-9a-fA-F]{6})");
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
            .character('§')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();

    private final Map<String, String> lines;
    private final PlaceholderResolver placeholders;

    private Messages(Map<String, String> lines, PlaceholderResolver placeholders) {
        this.lines = lines;
        this.placeholders = placeholders;
    }

    /** Reads every message under {@code section}, including the bundled ones the file lacks. */
    public static Messages from(YamlConfiguration yaml, String section, MessageStyle style) {
        Map<String, String> lines = new HashMap<>();
        collect(yaml.getDefaults() == null ? null : yaml.getDefaults().getConfigurationSection(section), lines);
        collect(yaml.getConfigurationSection(section), lines);
        return new Messages(Map.copyOf(lines), style.placeholders());
    }

    /** Like {@link #from}, for messages written at the top level as {@code <prefix><name>}. */
    public static Messages prefixed(YamlConfiguration yaml, String prefix, MessageStyle style) {
        Map<String, String> all = new HashMap<>();
        collect(yaml.getDefaults(), all);
        collect(yaml, all);
        Map<String, String> lines = new HashMap<>();
        all.forEach((key, value) -> {
            if (key.startsWith(prefix)) {
                lines.put(key.substring(prefix.length()), value);
            }
        });
        return new Messages(Map.copyOf(lines), style.placeholders());
    }

    private static void collect(ConfigurationSection section, Map<String, String> target) {
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            String value = section.getString(key);
            if (value != null) {
                target.put(key, LegacyFormat.toMiniMessage(value));
            }
        }
    }

    public Component component(Audience viewer, String key, TagResolver... resolvers) {
        return render(viewer, this.lines.getOrDefault(key, "<red>Missing message: " + key), resolvers);
    }

    /** Renders admin-written text already converted by {@link LegacyFormat}. */
    public Component render(Audience viewer, String template, TagResolver... resolvers) {
        String line = template;
        Player player = viewer instanceof Player online ? online : null;

        TagResolver.Builder tags = TagResolver.builder().resolvers(resolvers);
        Matcher matcher = EXTERNAL.matcher(line);
        StringBuilder result = new StringBuilder();
        for (int index = 0; matcher.find(); index++) {
            String tag = "external_" + index;
            tags.resolver(Placeholder.component(tag, external(player, matcher.group())));
            matcher.appendReplacement(result, "<" + tag + ">");
        }
        matcher.appendTail(result);
        return MINI_MESSAGE.deserialize(result.toString(), PlaceholderNames.all(tags.build()));
    }

    private Component external(Player viewer, String placeholder) {
        String value = this.placeholders.resolve(viewer, placeholder);
        // Some expansions answer with & codes (e.g. rank prefixes), others with section codes.
        value = AMPERSAND_HEX.matcher(value).replaceAll(match -> {
            StringBuilder hex = new StringBuilder("§x");
            match.group(1).chars().forEach(digit -> hex.append('§').append((char) digit));
            return hex.toString();
        });
        return LEGACY.deserialize(AMPERSAND_CODE.matcher(value).replaceAll("§"));
    }

    /** Sends a message unless it is configured as an empty string. */
    public void send(Audience audience, String key, TagResolver... resolvers) {
        if (!"".equals(this.lines.get(key))) {
            audience.sendMessage(component(audience, key, resolvers));
        }
    }
}
