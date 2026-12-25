package essentials.message;

import java.util.Map;
import java.util.regex.Pattern;

/**
 * Translates the message format used in the configuration files into MiniMessage, which is what
 * Paper actually understands:
 *
 * <ul>
 *   <li>legacy codes {@code &0}–{@code &f}, {@code &k}–{@code &o} and {@code &r} become
 *       their MiniMessage tag ({@code &c} → {@code <red>}), case-insensitive;</li>
 *   <li>hex colors {@code &#RRGGBB} become {@code <#RRGGBB>};</li>
 *   <li>as in the game, a color after {@code &k}–{@code &o} ends that style;</li>
 *   <li>{@code <nl>} breaks the line;</li>
 *   <li>{@code {placeholder}} becomes the tag {@code <placeholder>}, filled in later by the
 *       {@code TagResolver}s passed to {@link Messages}.</li>
 * </ul>
 *
 * <p>Translation runs once at load time and only over configuration text. Player input is injected
 * <b>after</b> parsing (via {@code Placeholder.unparsed}), so a player named {@code &cHacker}
 * is shown literally and cannot inject formatting.
 *
 * <p>MiniMessage tags written directly in the configuration file (e.g. {@code <gradient:...>}) are left
 * untouched, so both styles can be mixed.
 */
public final class LegacyFormat {

    private static final Map<Character, String> CODES = Map.ofEntries(
            // colors
            Map.entry('0', "black"),
            Map.entry('1', "dark_blue"),
            Map.entry('2', "dark_green"),
            Map.entry('3', "dark_aqua"),
            Map.entry('4', "dark_red"),
            Map.entry('5', "dark_purple"),
            Map.entry('6', "gold"),
            Map.entry('7', "gray"),
            Map.entry('8', "dark_gray"),
            Map.entry('9', "blue"),
            Map.entry('a', "green"),
            Map.entry('b', "aqua"),
            Map.entry('c', "red"),
            Map.entry('d', "light_purple"),
            Map.entry('e', "yellow"),
            Map.entry('f', "white"),
            // styles
            Map.entry('k', "obfuscated"),
            Map.entry('l', "bold"),
            Map.entry('m', "strikethrough"),
            Map.entry('n', "underlined"),
            Map.entry('o', "italic"),
            Map.entry('r', "reset"));

    private static final Pattern CODE = Pattern.compile("&(#[0-9a-fA-F]{6}|[0-9a-fA-Fk-oK-OrR])");
    /** Gradient as in the TAB plugin: {@code <#FFA600>text</#DBDBDB>} fades from the first color to the second. */
    private static final Pattern GRADIENT = Pattern.compile("<#([0-9a-fA-F]{6})>(.*?)</#([0-9a-fA-F]{6})>");
    /** Colors already in the format of the game, as most placeholders of other plugins answer. */
    private static final Pattern SECTION_HEX = Pattern.compile("§[xX]((?:§[0-9a-fA-F]){6})");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([a-zA-Z0-9_.-]+)}");

    private LegacyFormat() {
    }

    /** Rewrites the gradients of the TAB plugin as the ones of MiniMessage. */
    public static String gradients(String line) {
        return GRADIENT.matcher(line).replaceAll("<gradient:#$1:#$3>$2</gradient>");
    }

    /** Rewrites section signs, which MiniMessage refuses, as the {@code &} codes of the files. */
    public static String ampersands(String line) {
        return line.indexOf('§') < 0 ? line : SECTION_HEX.matcher(line)
                .replaceAll(match -> "&#" + match.group(1).replace("§", "")).replace('§', '&');
    }

    /** @return the line rewritten in MiniMessage syntax; {@code null} passes through. */
    public static String toMiniMessage(String line) {
        if (line == null || line.isEmpty()) {
            return line;
        }
        boolean[] styled = {false};
        String result = CODE.matcher(line.replace("<nl>", "<newline>")).replaceAll(match -> {
            String code = match.group(1);
            char letter = Character.toLowerCase(code.charAt(0));
            if (letter >= 'k' && letter <= 'o') {
                styled[0] = true;
                return "<" + CODES.get(letter) + ">";
            }
            // A color, or &r.
            String tag = "<" + (letter == '#' ? code : CODES.get(letter)) + ">";
            boolean reset = styled[0] && letter != 'r';
            styled[0] = false;
            return reset ? "<reset>" + tag : tag;
        });
        return PLACEHOLDER.matcher(result).replaceAll("<$1>");
    }
}
