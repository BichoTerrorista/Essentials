package essentials.custom;

import essentials.config.Language;
import essentials.config.YamlFiles;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.java.JavaPlugin;

/** The placeholders made by the admin in personalizados/placeholders.yml. Safe to use from any thread. */
public final class CustomPlaceholders {

    private static final String FILE = "personalizados/placeholders.yml";
    private static final Pattern VALID_NAME = Pattern.compile("[^%\\s]+");
    private static final Pattern HEX = Pattern.compile("&#([0-9a-fA-F]{6})");
    private static final Pattern CODE = Pattern.compile("&(?=[0-9a-fk-orA-FK-OR])");
    private static final Pattern ANY_COLOR = Pattern.compile("[&§](?:#[0-9a-fA-F]{6}|[0-9a-fk-orxA-FK-ORX])");
    /** Besides nothing at all, how other plugins say "does not have". */
    private static final Set<String> NEGATIVE = Set.of("false", "no", "não", "nao");

    /** Returns {@code has} or {@code empty}, depending on what {@code from} is for the player. */
    private record Rule(String from, String empty, String has) {
    }

    private final JavaPlugin plugin;
    /** What is being answered in this thread, to stop placeholders that lead back to themselves. */
    private final ThreadLocal<Set<String>> answering = ThreadLocal.withInitial(HashSet::new);
    private volatile Map<String, Rule> rules = Map.of();

    public CustomPlaceholders(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Reads the file without changing anything yet.
     *
     * @return the action that puts the new placeholders in use
     * @throws IllegalStateException when the file is not valid YAML
     */
    public Runnable prepare() {
        ConfigurationSection list = YamlFiles.loadAsWritten(this.plugin, FILE)
                .getConfigurationSection("placeholders");
        Map<String, Rule> found = new HashMap<>();
        for (String key : list == null ? Set.<String>of() : list.getKeys(false)) {
            String name = list.getString(key + ".nome", "").trim().toLowerCase(Locale.ROOT);
            if (name.isEmpty()) {
                continue;
            }
            if (!VALID_NAME.matcher(name).matches()) {
                this.plugin.getSLF4JLogger().warn(
                        Language.of("{}, {}: '{}' precisa ser só o nome, sem % nem espaços.",
                    "{}, {}: '{}' must be only the name, without % or spaces."), Language.file(FILE), key, name);
                continue;
            }
            Rule rule = new Rule(list.getString(key + ".origem", ""), colored(list.getString(key + ".texto-vazio", "")),
                    colored(list.getString(key + ".texto-preenchido", "")));
            if (found.putIfAbsent(name, rule) != null) {
                this.plugin.getSLF4JLogger().warn(Language.of("{}, {}: '{}' já foi usado mais acima.",
                    "{}, {}: '{}' was already used above."), Language.file(FILE), key, name);
            }
        }
        return () -> this.rules = Map.copyOf(found);
    }

    /**
     * @param fill puts the values of the player in the place of the placeholders of a text
     * @return {@code null} when there is no placeholder with this name
     */
    public String resolve(String name, UnaryOperator<String> fill) {
        String key = name.toLowerCase(Locale.ROOT);
        Rule rule = this.rules.get(key);
        if (rule == null) {
            return null;
        }
        Set<String> open = this.answering.get();
        if (!open.add(key)) {
            return "";
        }
        try {
            return fill.apply(has(rule.from(), fill.apply(rule.from())) ? rule.has() : rule.empty());
        } finally {
            open.remove(key);
            if (open.isEmpty()) {
                this.answering.remove();
            }
        }
    }

    /** A text that stayed as written means that the plugin of the placeholder is missing. */
    private static boolean has(String written, String value) {
        String text = ANY_COLOR.matcher(value).replaceAll("").trim().toLowerCase(Locale.ROOT);
        return !text.isEmpty() && !NEGATIVE.contains(text) && !value.equals(written);
    }

    /** With the section sign, which every plugin that shows the value understands. */
    private static String colored(String text) {
        String hex = HEX.matcher(text).replaceAll(match -> "§x" + match.group(1).replaceAll("(.)", "§$1"));
        return CODE.matcher(hex).replaceAll("§");
    }
}
