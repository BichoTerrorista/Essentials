package essentials.config;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Changes one value inside the text of a YAML file. Saving through {@link YamlConfiguration} would
 * rewrite the whole file, losing blank lines and quotes.
 */
public final class YamlText {

    private static final Pattern KEY = Pattern.compile("^( *)([^ #\\-][^:]*):(?: .*)?$");

    private YamlText() {
    }

    /** @return the text with the value of {@code path} replaced; unchanged when the path is not there */
    public static String set(String text, String path, Object value) {
        List<String> written = dump(path.substring(path.lastIndexOf('.') + 1), value);
        if (value instanceof List<?>) {
            // Bukkit writes the items level with the key; the bundled files indent them.
            written = written.stream().map(line -> line.startsWith("-") ? "  " + line : line).toList();
        }
        List<String> block = written;
        return edit(text, path, lines -> block);
    }

    /** Adds an entry at the end of the section {@code path}, leaving what is there as it is. */
    public static String add(String text, String path, String key, Object value) {
        List<String> entry = dump(key, value).stream().map(line -> "  " + line).toList();
        return edit(text, path, lines -> Stream.concat(lines.stream(), entry.stream()).toList());
    }

    /** Like {@link #set}, writing a list on one line: {@code key: ["a", "b"]}. */
    public static String setInline(String text, String path, List<String> values) {
        String key = path.substring(path.lastIndexOf('.') + 1);
        List<String> line = List.of(key + ": [" + String.join(", ", values.stream().map(value -> '"' + value + '"').toList()) + "]");
        return edit(text, path, lines -> line);
    }

    /** Like {@link #set}, for a list of texts: every item is written between double quotes. */
    public static String setQuoted(String text, String path, List<String> values) {
        if (values.isEmpty()) {
            return setInline(text, path, values);
        }
        List<String> block = new ArrayList<>(List.of(path.substring(path.lastIndexOf('.') + 1) + ":"));
        values.forEach(value -> block.add("  - \"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""));
        return edit(text, path, lines -> block);
    }

    /** The change gets and returns the lines of {@code path} without their indentation. */
    private static String edit(String text, String path, UnaryOperator<List<String>> change) {
        List<String> lines = new ArrayList<>(List.of(text.replace("\r\n", "\n").split("\n", -1)));
        List<String> parents = new ArrayList<>();
        for (int start = 0; start < lines.size(); start++) {
            Matcher key = KEY.matcher(lines.get(start));
            if (!key.matches()) {
                continue;
            }
            int indent = key.group(1).length();
            int depth = indent / 2;
            while (parents.size() > depth) {
                parents.removeLast();
            }
            parents.add(key.group(2));
            if (!String.join(".", parents).equals(path)) {
                continue;
            }
            // The value goes on while the lines are indented further; trailing blank lines are not its own.
            int end = start + 1;
            for (int next = start + 1; next < lines.size(); next++) {
                String line = lines.get(next);
                if (line.isBlank()) {
                    continue;
                }
                int column = line.length() - line.stripLeading().length();
                // A list may start in the same column as its option.
                if (column < indent || column == indent && !line.startsWith("- ", column)) {
                    break;
                }
                end = next + 1;
            }
            List<String> block = lines.subList(start, end);
            List<String> changed = change.apply(block.stream()
                    .map(line -> line.substring(Math.min(indent, line.length()))).toList());
            block.clear();
            block.addAll(changed.stream().map(line -> " ".repeat(indent) + line).toList());
            return String.join("\n", lines);
        }
        return text;
    }

    private static List<String> dump(String key, Object value) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().width(Integer.MAX_VALUE);
        yaml.set(key, value);
        return List.of(Quotes.standardize(yaml.saveToString()).stripTrailing().split("\n"));
    }
}
