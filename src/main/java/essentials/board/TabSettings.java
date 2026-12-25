package essentials.board;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/** Immutable snapshot of sistemas/tab.yml. */
public record TabSettings(
        boolean enabled,
        long period,
        String header,
        String footer,
        boolean names,
        boolean sort,
        List<Group> groups) {

    public static final String DEFAULT_GROUP = "_DEFAULT_";

    /** What a group shows before and after the nick in the tab list and above the head. */
    public record Group(String key, String tabPrefix, String tabSuffix, String tagPrefix, String tagSuffix) {
    }

    /** Everything off, for before the file is read. */
    public static TabSettings off() {
        return new TabSettings(false, 20L, "", "", false, false,
                List.of(new Group(DEFAULT_GROUP, "", "", "", "")));
    }

    public static TabSettings from(YamlConfiguration yaml) {
        return new TabSettings(
                yaml.getBoolean("ativado", true),
                Math.max(5L, Math.min(1200L, yaml.getLong("atualizar-ticks", 20L))),
                String.join("\n", yaml.getStringList("cabecalho")),
                String.join("\n", yaml.getStringList("rodape")),
                yaml.getBoolean("nomes-ativado", true),
                yaml.getBoolean("ordenar-por-grupo", true),
                groups(yaml.getConfigurationSection("grupos")));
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
                String tabPrefix = group.getString("tab-prefixo", "");
                String tabSuffix = group.getString("tab-sufixo", "");
                Group read = new Group(key, tabPrefix, tabSuffix,
                        group.getString("tag-prefixo", tabPrefix), group.getString("tag-sufixo", tabSuffix));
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
