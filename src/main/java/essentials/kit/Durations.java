package essentials.kit;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Times as typed in the kit commands: s, min, h, d and m, where m is a month of 30 days. */
public final class Durations {

    private static final long MINUTE = 60;
    private static final long HOUR = 60 * MINUTE;
    private static final long DAY = 24 * HOUR;
    private static final long MONTH = 30 * DAY;

    private static final Pattern PART = Pattern.compile("(\\d{1,9})(min|s|h|d|m)");

    private Durations() {
    }

    /** @return the seconds, or empty when the text is not a time */
    public static OptionalLong parse(String text) {
        String input = text.toLowerCase(Locale.ROOT);
        if (input.matches("\\d{1,9}")) {
            return OptionalLong.of(Long.parseLong(input));
        }
        Matcher part = PART.matcher(input);
        long total = 0;
        int end = 0;
        while (part.find() && part.start() == end) {
            long unit = switch (part.group(2)) {
                case "s" -> 1;
                case "min" -> MINUTE;
                case "h" -> HOUR;
                case "d" -> DAY;
                default -> MONTH;
            };
            total += Long.parseLong(part.group(1)) * unit;
            end = part.end();
        }
        return end > 0 && end == input.length() ? OptionalLong.of(total) : OptionalLong.empty();
    }

    /**
     * Writes a time such as "2 dias 3 horas 5 segundos", leaving out what is zero.
     *
     * @param words the singular and plural of each unit: mes, meses, dia, dias and so on
     */
    public static String format(long seconds, Map<String, String> words) {
        List<String> parts = new ArrayList<>();
        long rest = seconds;
        String[][] units = {{"mes", "meses"}, {"dia", "dias"}, {"hora", "horas"},
                {"minuto", "minutos"}, {"segundo", "segundos"}};
        long[] sizes = {MONTH, DAY, HOUR, MINUTE, 1};
        for (int i = 0; i < sizes.length; i++) {
            long amount = rest / sizes[i];
            rest %= sizes[i];
            if (amount > 0) {
                String key = units[i][amount == 1 ? 0 : 1];
                parts.add(amount + " " + words.getOrDefault(key, key));
            }
        }
        return String.join(" ", parts);
    }
}
