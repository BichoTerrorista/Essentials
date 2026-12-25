package essentials.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class MissingOptionsTest {

    private static final Path RESOURCES = Path.of("src/main/resources/idiomas/pt-BR");

    private static String add(String text, String bundled) {
        return MissingOptions.add(text, bundled, Set.of()).text();
    }

    /** Every option taken out of config.yml goes back to exactly where it was, section titles included. */
    @Test
    void eachOptionReturnsToItsPlace() throws Exception {
        String bundled = Files.readString(RESOURCES.resolve("config.yml")).replace("\r\n", "\n");
        List<String> lines = List.of(bundled.split("\n", -1));
        int checked = 0;
        for (int key = 0; key < lines.size(); key++) {
            if (!lines.get(key).matches("[A-Za-z].*:.*") || lines.get(key).startsWith("versao-config")) {
                continue;
            }
            int start = key;
            while (lines.get(start - 1).startsWith("#") && !lines.get(start - 1).startsWith("# ====")) {
                start--;
            }
            int end = key + 1;
            while (end < lines.size() && (lines.get(end).isBlank() || lines.get(end).startsWith(" "))) {
                end++;
            }
            List<String> without = new ArrayList<>(lines.subList(0, start));
            without.addAll(lines.subList(end, lines.size()));
            String expected = end == lines.size() ? bundled.stripTrailing() : bundled;
            String actual = add(String.join("\n", without), bundled);
            assertEquals(expected, end == lines.size() ? actual.stripTrailing() : actual, lines.get(key));
            checked++;
        }
        assertTrue(checked > 80, "only " + checked);
    }

    /** Files saved by Bukkit have another layout: each option, of any level, still goes back with its value. */
    @Test
    void anyOptionOfAnyFileIsRestored() throws Exception {
        List<Path> files;
        try (Stream<Path> walk = Files.walk(RESOURCES)) {
            files = walk.filter(path -> path.toString().endsWith(".yml")).toList();
        }
        for (Path path : files) {
            String bundled = Files.readString(path);
            YamlConfiguration all = parse(bundled);
            for (String key : all.getKeys(true)) {
                YamlConfiguration without = parse(bundled);
                without.set(key, null);
                String text = without.saveToString();
                YamlConfiguration restored = parse(add(text, bundled));
                for (String option : all.getKeys(true)) {
                    if (!all.isConfigurationSection(option) && !emptied(without, option)) {
                        assertEquals(all.get(option), restored.get(option), path + ": " + option + " without " + key);
                    }
                }
            }
        }
    }

    /** A section left as "{}" is on one line, where nothing can be inserted. */
    private static boolean emptied(YamlConfiguration yaml, String option) {
        for (int dot = option.indexOf('.'); dot > 0; dot = option.indexOf('.', dot + 1)) {
            String section = option.substring(0, dot);
            if (yaml.isConfigurationSection(section) && yaml.getConfigurationSection(section).getKeys(false).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    @Test
    void whatTheServerWroteStays() throws IOException {
        String mine = String.join("\r\n",
                "# minha nota", "b:   'x'   # do lado", "", "", "Extra: [1,2]", "vazio:", "texto: |", "  a", "  # nao e comentario", "",
                "s:", "    um: 5");
        String bundled = String.join("\n",
                "# topo", "", "# sobre a", "a: 1", "", "b: 2", "", "# sobre vazio", "vazio: 7", "", "texto: z", "",
                "# sobre c", "c:", "  - 1", "", "s:", "  um: 1", "  # sobre dois", "  dois: |", "    linha", "");

        MissingOptions.Result result = MissingOptions.add(mine, bundled, Set.of());

        assertEquals(List.of("a", "c", "s.dois"), result.added());
        assertEquals(String.join("\r\n",
                "# sobre a", "a: 1", "", "# minha nota", "b:   'x'   # do lado", "", "", "Extra: [1,2]", "vazio:", "texto: |",
                "  a", "  # nao e comentario", "", "# sobre c", "c:", "  - 1", "",
                "s:", "    um: 5", "    # sobre dois", "    dois: |", "      linha"), result.text());
    }

    @Test
    void aCommentLeftBehindIsNotRepeated() {
        String bundled = "# um\na: 1\n\n# dois\n# mais\nb: 2\n\n# tres\nc: 3\n";

        assertEquals(bundled, add(bundled.replace("b: 2\n", ""), bundled));
        assertEquals(bundled, add(bundled.replace("# dois\n# mais\nb: 2\n\n", ""), bundled));
    }

    @Test
    void removedEntriesDoNotComeBack() {
        String bundled = "Ativar: true\nGrupos:\n  vip:\n    p: 1\n  _DEFAULT_:\n    p: 2\n";
        Set<String> entries = Set.of("Grupos");

        assertEquals("Grupos:\n  meu:\n    p: 9\n",
                MissingOptions.add("Ativar: false\nGrupos:\n  meu:\n    p: 9\n", bundled, entries).text()
                        .replace("Ativar: false\n", ""));
        assertEquals("Ativar: true\nGrupos:\n  meu:\n    p: 9\n",
                MissingOptions.add("Grupos:\n  meu:\n    p: 9\n", bundled, entries).text());
        assertEquals(List.of(), MissingOptions.add("Ativar: true\n", bundled, entries).added());
    }

    private static YamlConfiguration parse(String text) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(text);
        return yaml;
    }
}
