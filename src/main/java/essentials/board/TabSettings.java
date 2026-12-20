package essentials.board;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/** Immutable snapshot of tab.yml. */
public record TabSettings(
        boolean enabled,
        long period,
        List<String> header,
        List<String> footer,
        boolean names,
        boolean sort,
        List<Group> groups) {

    public static final String DEFAULT_GROUP = "_DEFAULT_";

    /** What a group shows before and after the nick in the tab list and above the head. */
    public record Group(String key, String tabPrefix, String tabSuffix, String tagPrefix, String tagSuffix) {
    }

    /** Everything off, for before the file is read. */
    public static TabSettings off() {
        return new TabSettings(false, 20L, List.of(), List.of(), false, false,
                List.of(new Group(DEFAULT_GROUP, "", "", "", "")));
    }

    public static TabSettings from(YamlConfiguration yaml) {
        return new TabSettings(
                yaml.getBoolean("Ativar", true),
                Math.max(5L, Math.min(1200L, yaml.getLong("Atualizar ticks", 20L))),
                List.copyOf(yaml.getStringList("Cabecalho")),
                List.copyOf(yaml.getStringList("Rodape")),
                yaml.getBoolean("Nomes ativar", true),
                yaml.getBoolean("Ordenar por grupo", true),
                groups(yaml.getConfigurationSection("Grupos")));
    }

    /** The groups in the order of the file, with the default one always last. */
    private static List<Group> groups(ConfigurationSection section) {
        List<Group> list = new ArrayList<>();
        Group fallback = new Group(DEFAULT_GROUP, "", "", "", "");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                ConfigurationSection group = section.getConfigurationSection(key);
                if (group == null) {
                    continue;
                }
                String tabPrefix = group.getString("tabprefix", "");
                String tabSuffix = group.getString("tabsuffix", "");
                Group read = new Group(key, tabPrefix, tabSuffix,
                        group.getString("tagprefix", tabPrefix), group.getString("tagsuffix", tabSuffix));
                if (key.toUpperCase(Locale.ROOT).equals(DEFAULT_GROUP)) {
                    fallback = read;
                } else {
                    list.add(read);
                }
            }
        }
        list.add(fallback);
        return List.copyOf(list);
    }
}
