package essentials.config;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.nodes.CollectionNode;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.NodeTuple;
import org.yaml.snakeyaml.nodes.ScalarNode;
import org.yaml.snakeyaml.nodes.SequenceNode;

/**
 * How each option, comment and text of one bundled file is written in every version of it: the one of before
 * the names were standardized, the Portuguese and the English. The three have the same options in the same
 * lines, so reading them side by side is the whole translation.
 */
public final class Dictionary {

    /** Every bundled file, by its Portuguese path, except the menus. */
    static final List<String> FILES = List.of(
            "config.yml",
            "comandos/back.yml", "comandos/bigorna.yml", "comandos/clearchat.yml", "comandos/compactar.yml",
            "comandos/derreter.yml", "comandos/echest.yml", "comandos/editaritem.yml", "comandos/enchant.yml",
            "comandos/feed.yml", "comandos/fly.yml", "comandos/gamemode.yml", "comandos/giveall.yml",
            "comandos/god.yml", "comandos/hat.yml", "comandos/heal.yml", "comandos/home.yml",
            "comandos/invsee.yml", "comandos/iteminfo.yml", "comandos/kit.yml", "comandos/lobby.yml", "comandos/loja.yml",
            "comandos/luz.yml", "comandos/mobspawner.yml", "comandos/nick.yml", "comandos/online.yml", "comandos/ping.yml",
            "comandos/potion.yml", "comandos/skull.yml", "comandos/spawn.yml",
            "comandos/sudo.yml", "comandos/tag.yml", "comandos/teleporte.yml", "comandos/tpa.yml",
            "comandos/trash.yml", "comandos/vanish.yml", "comandos/warp.yml", "comandos/whitelist.yml",
            "comandos/workbench.yml", "comandos/worldborderset.yml",
            "sistemas/anuncios.yml", "sistemas/scoreboard.yml", "sistemas/spawner.yml", "sistemas/stack.yml",
            "sistemas/tab.yml",
            "personalizados/comandos.yml", "personalizados/placeholders.yml");

    /** Newer than its file: a file without the whole section gets it, with the examples. */
    private static final String SERVER_NAMES = "nomes-dos-servidores";

    /** Sections whose entries belong to the server; one it removed does not come back. */
    private static final Map<String, Set<String>> ENTRY_SECTIONS = Map.of(
            "config.yml", Set.of("perda-ao-morrer.porcentagens"),
            "sistemas/anuncios.yml", Set.of("anuncios"),
            "sistemas/spawner.yml", Set.of("chances"),
            "sistemas/tab.yml", Set.of("grupos"),
            "sistemas/scoreboard.yml", Set.of("mundos"),
            "comandos/potion.yml", Set.of("apelidos"),
            "comandos/online.yml", Set.of(SERVER_NAMES),
            "personalizados/comandos.yml", Set.of("comandos"),
            "personalizados/placeholders.yml", Set.of("placeholders"),
            "personalizados/menus/MenuCash.yml", Set.of("itens"));

    /** The files with texts that changed since the names were standardized; the earlier ones are in "textos-anteriores". */
    private static final Set<String> REPLACED_TEXTS = Set.of("comandos/editaritem.yml", "comandos/kit.yml",
            "comandos/online.yml");

    private static final int OLD = 0;
    private static final int PORTUGUESE = 1;
    private static final int ENGLISH = 2;
    private static final int VERSIONS = 3;
    /** Name of the only child of a list whose items have options. */
    private static final String ITEM = "-";

    /** A text in each version: its value, and how it is written in the file. */
    private record Default(String[] values, String[] written) {
    }

    /** One option. */
    private static final class Option {

        private final String[] names;
        private final Map<String, Option> children = new LinkedHashMap<>();
        /** The bundled values that are not the same in every version; of a list, those of its items. */
        private final List<Default> defaults = new ArrayList<>();
        /** Texts that came here in earlier versions, in any language, and were replaced since. */
        private final Set<String> replaced = new HashSet<>();
        /** What the entries made by the admin have inside; null when the section is not of entries. */
        private Option entry;
        private boolean entries;

        private Option(String... names) {
            this.names = names;
        }

        private Option find(String name) {
            for (Option child : this.children.values()) {
                for (String known : child.names) {
                    if (known.equals(name)) {
                        return child;
                    }
                }
            }
            return null;
        }

        /** Whether a name inside this option is only a label, which the admin may have chosen. */
        private boolean labels(boolean section) {
            return this.entries && (section || this.entry == null);
        }
    }

    /** A piece of the text to be replaced. */
    private record Change(int start, int end, String text) {
    }

    /** Read only once: a reload uses every file again, and what came in the jar does not change. */
    private static final Map<String, Dictionary> READ = new ConcurrentHashMap<>();

    private final Option root = new Option("", "", "");
    private final List<List<String>> lines = new ArrayList<>();
    private final Set<String> entrySections;

    private Dictionary(List<String> versions, Set<String> entrySections) {
        this.entrySections = entrySections;
        Node[] nodes = new Node[VERSIONS];
        for (int version = 0; version < VERSIONS; version++) {
            nodes[version] = compose(versions.get(version));
            this.lines.add(versions.get(version).lines().map(String::strip).toList());
        }
        learn(this.root, "", nodes, versions);
    }

    /** @param path Portuguese path of a bundled file; every menu uses the one of the example */
    public static Dictionary of(JavaPlugin plugin, String path) {
        return READ.computeIfAbsent(path, key -> read(plugin, key));
    }

    private static Dictionary read(JavaPlugin plugin, String path) {
        Dictionary dictionary = new Dictionary(List.of(
                YamlFiles.resource(plugin, "antigo", path),
                YamlFiles.resource(plugin, Language.PORTUGUESE.code(), path),
                YamlFiles.resource(plugin, Language.ENGLISH.code(), Language.ENGLISH.path(path))),
                ENTRY_SECTIONS.getOrDefault(path, Set.of()));
        if (REPLACED_TEXTS.contains(path)) {
            for (Language language : Language.values()) {
                replaced(compose(YamlFiles.resource(plugin, "textos-anteriores/" + language.code(),
                        language.path(path))), dictionary.root);
            }
        }
        return dictionary;
    }

    private static void replaced(Node node, Option option) {
        if (node instanceof MappingNode mapping) {
            for (NodeTuple tuple : mapping.getValue()) {
                replaced(tuple.getValueNode(), Objects.requireNonNull(option.find(name(tuple)), name(tuple)));
            }
        } else {
            option.replaced.add(value(node));
        }
    }

    /**
     * A file that also knows the values of a section of another one, which are the ones written into new files
     * of its kind.
     */
    static Dictionary withValuesOf(JavaPlugin plugin, String path, Dictionary other, String section) {
        Dictionary dictionary = read(plugin, path); // changed below, so it is not the shared one
        Option source = other.root.children.get(section);
        source.children.forEach((name, option) -> {
            Option own = dictionary.root.children.get(name);
            if (own != null) {
                own.defaults.addAll(option.defaults);
            }
        });
        return dictionary;
    }

    private static Node compose(String text) {
        return new Yaml(new LoaderOptions()).compose(new StringReader(text));
    }

    private void learn(Option option, String path, Node[] nodes, List<String> texts) {
        if (nodes[OLD] instanceof MappingNode) {
            boolean entries = this.entrySections.contains(path);
            option.entries |= entries;
            for (int i = 0; i < ((MappingNode) nodes[OLD]).getValue().size(); i++) {
                String[] names = new String[VERSIONS];
                Node[] values = new Node[VERSIONS];
                for (int version = 0; version < VERSIONS; version++) {
                    NodeTuple tuple = ((MappingNode) nodes[version]).getValue().get(i);
                    names[version] = ((ScalarNode) tuple.getKeyNode()).getValue();
                    values[version] = tuple.getValueNode();
                }
                Option child = option.children.computeIfAbsent(names[PORTUGUESE], name -> new Option(names));
                learn(child, path.isEmpty() ? names[PORTUGUESE] : path + "." + names[PORTUGUESE], values, texts);
                if (entries && !child.children.isEmpty()) {
                    if (option.entry == null) {
                        option.entry = new Option("", "", "");
                    }
                    learn(option.entry, path + ".*", values, texts);
                }
            }
        } else if (nodes[OLD] instanceof SequenceNode list && list.getFlowStyle() != DumperOptions.FlowStyle.FLOW) {
            for (int i = 0; i < list.getValue().size(); i++) {
                Node[] items = new Node[VERSIONS];
                for (int version = 0; version < VERSIONS; version++) {
                    items[version] = ((SequenceNode) nodes[version]).getValue().get(i);
                }
                if (items[OLD] instanceof MappingNode) {
                    learn(option.children.computeIfAbsent(ITEM, name -> new Option(ITEM, ITEM, ITEM)),
                            path + "." + ITEM, items, texts);
                } else {
                    remember(option, items, texts);
                }
            }
        } else {
            remember(option, nodes, texts);
        }
    }

    private static void remember(Option option, Node[] nodes, List<String> texts) {
        String[] values = new String[VERSIONS];
        String[] written = new String[VERSIONS];
        for (int version = 0; version < VERSIONS; version++) {
            values[version] = value(nodes[version]);
            written[version] = new Positions(texts.get(version)).text(nodes[version]);
        }
        if (!values[OLD].equals(values[PORTUGUESE]) || !values[PORTUGUESE].equals(values[ENGLISH])) {
            option.defaults.add(new Default(values, written));
        }
    }

    /** The value of a text, or of a list written in one line, which is translated as a whole. */
    private static String value(Node node) {
        return node instanceof SequenceNode list ? list.getValue().stream().map(Dictionary::value).toList().toString()
                : node instanceof ScalarNode scalar ? scalar.getValue() : "";
    }

    /** @return the option in the language in use, from its Portuguese path */
    public String active(String path) {
        Option option = this.root;
        List<String> names = new ArrayList<>();
        for (String name : path.split("\\.")) {
            Option child = option == null ? null : option.children.get(name);
            names.add(child == null ? name : child.names[target()]);
            option = child != null ? child : option == null ? null : option.entry;
        }
        return String.join(".", names);
    }

    /** The sections whose entries belong to the server, in the language in use, for completing its file. */
    Set<String> entrySections(YamlConfiguration yaml) {
        Set<String> active = new HashSet<>();
        this.entrySections.forEach(section -> active.add(active(section)));
        if (this.entrySections.contains(SERVER_NAMES) && !yaml.contains(active(SERVER_NAMES))) {
            active.remove(active(SERVER_NAMES));
        }
        return active;
    }

    /** Whether the options at the start of the lines of a file have only names from before the standard. */
    public boolean old(YamlConfiguration yaml) {
        return yaml.getKeys(false).stream().noneMatch(name -> {
            Option option = this.root.find(name);
            // The option of the language is the one that an admin may copy into a file of any version.
            return option != null && !option.names[OLD].equals(name) && !name.equals(Language.ENGLISH.option());
        });
    }

    private static int target() {
        return Language.current() == Language.ENGLISH ? ENGLISH : PORTUGUESE;
    }

    /**
     * Writes a file in the language in use: the names of the options, the comments of the plugin and the texts
     * that are still the ones that came with it. What the server wrote stays as it is.
     *
     * @return the same text when there is nothing to change, or when the values would not be the same
     * @throws RuntimeException when the text is not valid YAML
     */
    public String convert(String text) {
        String mark = text.startsWith("\uFEFF") ? "\uFEFF" : "";
        String newline = text.contains("\r\n") ? "\r\n" : "\n";
        String body = text.substring(mark.length()).replace("\r\n", "\n");
        if (!(compose(body) instanceof MappingNode mapping)) {
            return text;
        }
        int source = version(mapping);
        List<Change> changes = new ArrayList<>();
        Set<Integer> inside = new HashSet<>();
        Map<String, Set<String>> swapped = new HashMap<>();
        walk(mapping, start(names(mapping)), source, new Positions(body), changes, inside, swapped);
        comments(body, source, inside, changes);
        if (changes.isEmpty()) {
            return text;
        }
        changes.sort((a, b) -> Integer.compare(a.start(), b.start()));
        StringBuilder result = new StringBuilder();
        int copied = 0;
        for (Change change : changes) {
            result.append(body, copied, change.start()).append(change.text());
            copied = change.end();
        }
        String converted = result.append(body, copied, body.length()).toString();
        if (!same(canonical(YamlFiles.parse("", body)), canonical(YamlFiles.parse("", converted)), swapped)) {
            throw new IllegalStateException(Language.of("os valores do arquivo mudariam", "the values of the file would change"));
        }
        return mark + converted.replace("\n", newline);
    }

    /** A file made only of entries may have them outside the section. */
    private Option start(Collection<String> names) {
        Option only = this.root.children.size() == 1 ? this.root.children.values().iterator().next() : null;
        if (only == null || only.entry == null || names.stream()
                .anyMatch(name -> this.root.find(name) != null)) {
            return this.root;
        }
        return only;
    }

    /** @return the version whose names the file has more of */
    private int version(MappingNode mapping) {
        int[] found = new int[VERSIONS];
        count(mapping, start(names(mapping)), found);
        int best = target();
        for (int version = 0; version < VERSIONS; version++) {
            if (found[version] > found[best]) {
                best = version;
            }
        }
        return best;
    }

    private static void count(Node node, Option option, int[] found) {
        if (node instanceof SequenceNode list && option.children.containsKey(ITEM)) {
            list.getValue().forEach(item -> count(item, option.children.get(ITEM), found));
        } else if (node instanceof MappingNode mapping) {
            for (NodeTuple tuple : mapping.getValue()) {
                Option child = child(option, name(tuple), tuple.getValueNode() instanceof MappingNode);
                if (child == null) {
                    continue;
                }
                boolean label = option.labels(tuple.getValueNode() instanceof MappingNode);
                for (int version = 0; version < VERSIONS && !label; version++) {
                    if (child.names[version].equals(name(tuple))) {
                        found[version]++;
                    }
                }
                count(tuple.getValueNode(), child, found);
            }
        }
    }

    /** The option of that name; inside a section of entries, what any entry has. */
    private static Option child(Option option, String name, boolean section) {
        return option.entry != null && section ? option.entry : option.find(name);
    }

    private void walk(Node node, Option option, int source, Positions positions, List<Change> changes,
            Set<Integer> inside, Map<String, Set<String>> swapped) {
        int target = target();
        if (node instanceof MappingNode mapping) {
            Set<String> names = new HashSet<>(names(mapping));
            for (NodeTuple tuple : mapping.getValue()) {
                String name = name(tuple);
                Option known = option.find(name);
                Option child = child(option, name, tuple.getValueNode() instanceof MappingNode);
                boolean label = option.labels(tuple.getValueNode() instanceof MappingNode);
                if (known != null && (!label || known.names[source].equals(name))) {
                    String wanted = known.names[target];
                    if (!wanted.equals(name) && names.add(wanted)) {
                        changes.add(positions.change(tuple.getKeyNode(), wanted));
                    }
                }
                if (child != null) {
                    walk(tuple.getValueNode(), child, source, positions, changes, inside, swapped);
                } else {
                    skip(tuple.getValueNode(), inside);
                }
            }
        } else if (node instanceof SequenceNode list && (list.getFlowStyle() != DumperOptions.FlowStyle.FLOW
                || option.defaults.isEmpty())) {
            Option item = option.children.getOrDefault(ITEM, option);
            list.getValue().forEach(each -> walk(each, item, source, positions, changes, inside, swapped));
        } else {
            skip(node, inside);
            String written = value(node);
            if (option.replaced.contains(written)) {
                Default value = option.defaults.getFirst();
                changes.add(positions.change(node, value.written[target]));
                swapped.computeIfAbsent(written, text -> new HashSet<>()).add(value.values[target]);
                return;
            }
            for (Default value : source == target ? List.<Default>of() : option.defaults) {
                if (value.values[source].equals(written)) {
                    if (!value.values[target].equals(written)) {
                        changes.add(positions.change(node, value.written[target]));
                        swapped.computeIfAbsent(written, text -> new HashSet<>()).add(value.values[target]);
                    }
                    break;
                }
            }
        }
    }

    /** The lines of a text of more than one line are not comments, even when they start with "#". */
    private static void skip(Node node, Set<Integer> inside) {
        if (node instanceof CollectionNode<?> collection) {
            for (Object part : collection.getValue()) {
                if (part instanceof NodeTuple tuple) {
                    skip(tuple.getValueNode(), inside);
                } else if (part instanceof Node item) {
                    skip(item, inside);
                }
            }
        } else if (node.getEndMark().getLine() > node.getStartMark().getLine()) {
            boolean block = node instanceof ScalarNode scalar && (scalar.getScalarStyle() == DumperOptions.ScalarStyle.LITERAL
                    || scalar.getScalarStyle() == DumperOptions.ScalarStyle.FOLDED);
            int end = node.getEndMark().getLine() - (block ? 1 : 0);
            for (int line = node.getStartMark().getLine(); line <= end; line++) {
                inside.add(line);
            }
        }
    }

    private void comments(String body, int source, Set<Integer> inside, List<Change> changes) {
        int target = target();
        if (source == target) {
            return;
        }
        Map<String, String> known = new HashMap<>();
        for (int i = 0; i < this.lines.get(source).size(); i++) {
            String from = this.lines.get(source).get(i);
            String to = this.lines.get(target).get(i);
            int at = comment(from);
            if (at >= 0) {
                known.putIfAbsent(from.substring(at), to.substring(comment(to)));
            }
        }
        int start = 0;
        int number = 0;
        for (String line : body.split("\n", -1)) {
            int at = inside.contains(number) ? -1 : comment(line);
            String wanted = at < 0 ? null : known.get(line.substring(at).stripTrailing());
            if (wanted != null && !wanted.equals(line.substring(at).stripTrailing())) {
                changes.add(new Change(start + at, start + line.length(), wanted));
            }
            start += line.length() + 1;
            number++;
        }
    }

    /** @return where the comment of a line starts, or -1; a "#" between quotes is part of the text */
    private static int comment(String line) {
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\\' && quoted) {
                i++;
            } else if (c == '"') {
                quoted = !quoted;
            } else if (c == '#' && !quoted && (i == 0 || Character.isWhitespace(line.charAt(i - 1)))) {
                return i;
            }
        }
        return -1;
    }

    private static List<String> names(MappingNode mapping) {
        return mapping.getValue().stream().map(Dictionary::name).toList();
    }

    private static String name(NodeTuple tuple) {
        return tuple.getKeyNode() instanceof ScalarNode scalar ? scalar.getValue() : tuple.getKeyNode().toString();
    }

    private static boolean same(ConfigurationSection before, ConfigurationSection after, Map<String, Set<String>> swapped) {
        Map<String, Object> old = before.getValues(true);
        Map<String, Object> now = after.getValues(true);
        // The labels of the entries may be others, so they are compared in their order.
        List<Object> values = List.copyOf(plain(now.values()));
        List<Object> wanted = List.copyOf(plain(old.values()));
        if (values.size() != wanted.size()) {
            return false;
        }
        for (int i = 0; i < values.size(); i++) {
            if (!same(wanted.get(i), values.get(i), swapped)) {
                return false;
            }
        }
        return true;
    }

    private static List<Object> plain(Collection<Object> values) {
        return values.stream().map(value -> value instanceof ConfigurationSection ? "" : value == null ? "" : value).toList();
    }

    private static boolean same(Object before, Object after, Map<String, Set<String>> swapped) {
        if (Objects.equals(before, after)
                || swapped.getOrDefault(String.valueOf(before), Set.of()).contains(String.valueOf(after))) {
            return true;
        }
        if (before instanceof List<?> old && after instanceof List<?> now) {
            if (old.size() != now.size()) {
                return false;
            }
            for (int i = 0; i < old.size(); i++) {
                if (!same(old.get(i), now.get(i), swapped)) {
                    return false;
                }
            }
            return true;
        }
        if (before instanceof Map<?, ?> old && after instanceof Map<?, ?> now) {
            return old.keySet().equals(now.keySet())
                    && old.keySet().stream().allMatch(key -> same(old.get(key), now.get(key), swapped));
        }
        return false;
    }

    /** @return the same values under the Portuguese names, which are the ones the code uses */
    public YamlConfiguration canonical(YamlConfiguration yaml) {
        YamlConfiguration result = new YamlConfiguration();
        copy(yaml, start(yaml.getKeys(false)), result);
        return result;
    }

    private static void copy(ConfigurationSection from, Option option, ConfigurationSection to) {
        for (String name : from.getKeys(false)) {
            Object value = from.get(name);
            Option child = option == null ? null : child(option, name, value instanceof ConfigurationSection);
            String wanted = child == null || option.labels(value instanceof ConfigurationSection) ? name : child.names[PORTUGUESE];
            if (!wanted.equals(name) && from.contains(wanted, true)) {
                // Both names are in the file: the current one is the one that counts.
                continue;
            }
            if (value instanceof ConfigurationSection section) {
                copy(section, child, to.createSection(wanted));
            } else if (value instanceof List<?> list && child != null && child.children.containsKey(ITEM)) {
                to.set(wanted, list.stream().map(item -> item instanceof Map<?, ?> map
                        ? renamed(map, child.children.get(ITEM)) : item).toList());
            } else {
                to.set(wanted, value);
            }
        }
    }

    private static Map<String, Object> renamed(Map<?, ?> item, Option option) {
        Map<String, Object> result = new LinkedHashMap<>();
        item.forEach((name, value) -> {
            Option known = option.find(String.valueOf(name));
            result.putIfAbsent(known == null ? String.valueOf(name) : known.names[PORTUGUESE], value);
        });
        return result;
    }

    /** Turns the marks of the parser, which count code points, into places of the text, which may have emoji. */
    private static final class Positions {

        private final String text;
        private final boolean direct;

        private Positions(String text) {
            this.text = text;
            this.direct = text.codePointCount(0, text.length()) == text.length();
        }

        private int at(int points) {
            return this.direct ? points : this.text.offsetByCodePoints(0, points);
        }

        private String text(Node node) {
            return this.text.substring(at(node.getStartMark().getIndex()), at(node.getEndMark().getIndex()));
        }

        private Change change(Node node, String text) {
            return new Change(at(node.getStartMark().getIndex()), at(node.getEndMark().getIndex()), text);
        }
    }
}
