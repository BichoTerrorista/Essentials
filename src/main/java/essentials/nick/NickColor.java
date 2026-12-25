package essentials.nick;

import essentials.message.LegacyFormat;
import java.util.Objects;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.minimessage.tag.standard.StandardTags;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/**
 * The name of a player with the colors they chose. What the player types is only read for its colors: the
 * letters are always the ones of the real name, and nothing else (clicks, hovers, styles) goes along.
 *
 * @param component the name, for the messages
 * @param legacy    the same with section signs, for the placeholder
 */
public record NickColor(Component component, String legacy) {

    /** The longest text kept in the database. */
    static final int MAX_LENGTH = 255;

    /** Any other tag stays as text, which makes the text different from the name. */
    private static final MiniMessage COLORS = MiniMessage.builder()
            .tags(TagResolver.resolver(StandardTags.color(), StandardTags.gradient(), StandardTags.rainbow(),
                    StandardTags.transition(), StandardTags.reset()))
            .build();
    private static final Pattern BARE_HEX = Pattern.compile("#[0-9a-fA-F]{6}");
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
            .character('§')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();

    /**
     * @param written only the colors ({@code &e}, {@code &#RRGGBB}, {@code <gradient:...>}), or the name with them
     * @return {@code null} when it has no color, or any text other than the name
     */
    public static NickColor of(String written, String name) {
        String text = written.trim().replace('§', '&');
        if (text.isEmpty() || text.length() > MAX_LENGTH) {
            return null;
        }
        TextColor[] colors = colors(BARE_HEX.matcher(text).matches() ? "&" + text : text, name);
        boolean colored = false;
        TextComponent.Builder result = Component.text();
        int start = 0;
        for (int i = 0; colors != null && i < colors.length; i++) {
            colored |= colors[i] != null;
            if (i + 1 == colors.length || !Objects.equals(colors[i], colors[i + 1])) {
                result.append(Component.text(name.substring(start, i + 1), colors[i]));
                start = i + 1;
            }
        }
        if (!colored) {
            return null;
        }
        Component component = result.build();
        return new NickColor(component, LEGACY.serialize(component));
    }

    /** The color of each letter of the name, or null when the text is not only colors. */
    private static TextColor[] colors(String text, String name) {
        TextColor[] colors = read(text, name);
        if (colors != null) {
            return colors;
        }
        // Only colors: the name goes inside them, before the first tag that closes.
        int close = text.indexOf("</");
        int at = close < 0 ? text.length() : close;
        return read(text.substring(0, at) + name + text.substring(at), name);
    }

    private static TextColor[] read(String text, String name) {
        StringBuilder letters = new StringBuilder();
        TextColor[] colors = new TextColor[name.length()];
        collect(COLORS.deserialize(LegacyFormat.toMiniMessage(LegacyFormat.gradients(text))), null, letters, colors);
        return letters.toString().equalsIgnoreCase(name) ? colors : null;
    }

    private static void collect(Component part, TextColor inherited, StringBuilder letters, TextColor[] colors) {
        TextColor color = part.color() != null ? part.color() : inherited;
        if (part instanceof TextComponent text) {
            for (int i = 0; i < text.content().length(); i++) {
                if (letters.length() < colors.length) {
                    colors[letters.length()] = color;
                }
                letters.append(text.content().charAt(i));
            }
        }
        part.children().forEach(child -> collect(child, color, letters, colors));
    }
}
