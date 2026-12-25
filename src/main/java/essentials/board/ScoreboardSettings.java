package essentials.board;

import essentials.config.Language;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.slf4j.Logger;

/** Immutable snapshot of sistemas/scoreboard.yml. */
public record ScoreboardSettings(
        boolean enabled,
        long period,
        boolean hideNumbers,
        Optional<Layout> fallback,
        Map<String, Optional<Layout>> worlds) {

    /** The game shows 15 lines of a sidebar at most. */
    public static final int MAX_LINES = 15;

    /** A title and the lines under it, as written in the file. */
    public record Layout(String title, List<String> lines) {
    }

    public static ScoreboardSettings off() {
        return new ScoreboardSettings(false, 20L, true, Optional.empty(), Map.of());
    }

    /** The scoreboard for that world: the one of "mundos", or else "padrao"; empty when it has none. */
    public Optional<Layout> layout(String world) {
        Optional<Layout> own = this.worlds.get(world.toLowerCase(Locale.ROOT));
        return own != null ? own : this.fallback;
    }

    public static ScoreboardSettings from(YamlConfiguration yaml, Logger log) {
        Optional<Layout> fallback = layout(yaml.getConfigurationSection("padrao"), null, "padrao", log);
        Map<String, Optional<Layout>> worlds = new HashMap<>();
        ConfigurationSection section = yaml.getConfigurationSection("mundos");
        if (section != null) {
            for (String world : section.getKeys(false)) {
                worlds.put(world.toLowerCase(Locale.ROOT),
                        layout(section.getConfigurationSection(world), fallback.orElse(null), "mundos." + world, log));
            }
        }
        return new ScoreboardSettings(
                yaml.getBoolean("ativado", true),
                Math.max(5L, Math.min(1200L, yaml.getLong("atualizar-ticks", 20L))),
                yaml.getBoolean("ocultar-numeros", true),
                fallback,
                Map.copyOf(worlds));
    }

    /**
     * A world without a title or lines of its own takes those of "padrao". No line at all
     * means no scoreboard there.
     */
    private static Optional<Layout> layout(ConfigurationSection section, Layout inherited, String path, Logger log) {
        if (section == null) {
            return Optional.empty();
        }
        String title = section.getString("titulo", inherited != null ? inherited.title() : "");
        List<String> lines = section.contains("linhas") ? section.getStringList("linhas")
                : inherited != null ? inherited.lines() : List.of();
        if (lines.size() > MAX_LINES) {
            log.warn(Language.of(
                    "sistemas/scoreboard.yml: '{}' tem mais de {} linhas; as que passam disso são ignoradas",
                    "systems/scoreboard.yml: '{}' has more than {} lines, the extra ones are ignored"),
                    Language.of(path, path.replace("padrao", "default").replace("mundos.", "worlds.")), MAX_LINES);
            lines = lines.subList(0, MAX_LINES);
        }
        return lines.isEmpty() ? Optional.empty() : Optional.of(new Layout(title, List.copyOf(lines)));
    }
}
