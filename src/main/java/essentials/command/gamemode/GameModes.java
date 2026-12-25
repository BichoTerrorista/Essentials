package essentials.command.gamemode;

import essentials.config.Language;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.bukkit.GameMode;
import org.bukkit.configuration.file.YamlConfiguration;
import org.slf4j.Logger;

/** The "modos" section of gamemode.yml: what can be typed and what is shown for each mode. */
public record GameModes(Map<String, GameMode> shortcuts, Map<GameMode, String> names, List<String> suggestions) {

    private static final List<GameMode> ORDER =
            List.of(GameMode.SURVIVAL, GameMode.CREATIVE, GameMode.ADVENTURE, GameMode.SPECTATOR);

    static GameModes from(YamlConfiguration yaml, Logger logger) {
        Map<String, GameMode> shortcuts = new HashMap<>();
        Map<GameMode, String> names = new EnumMap<>(GameMode.class);
        List<List<String>> perMode = new ArrayList<>();

        for (GameMode mode : ORDER) {
            String path = "modos." + optionOf(mode);
            names.put(mode, yaml.getString(path + ".nome", mode.name()));
            List<String> accepted = new ArrayList<>();
            for (String raw : yaml.getStringList(path + ".atalhos")) {
                String shortcut = raw.toLowerCase(Locale.ROOT);
                GameMode previous = shortcuts.putIfAbsent(shortcut, mode);
                if (previous == null) {
                    accepted.add(shortcut);
                } else if (previous != mode) {
                    logger.warn(Language.of("comandos/gamemode.yml: '{}' está em dois modos, valendo {}.",
                    "commands/gamemode.yml: '{}' is used by two modes, keeping {}."), shortcut, previous);
                }
            }
            perMode.add(accepted);
        }

        // First shortcut of each mode, then the second of each: 0 1 2 3 s c a sp.
        List<String> suggestions = new ArrayList<>();
        for (int position = 0; position < 2; position++) {
            for (List<String> accepted : perMode) {
                if (position < accepted.size()) {
                    suggestions.add(accepted.get(position));
                }
            }
        }
        return new GameModes(Map.copyOf(shortcuts), Map.copyOf(names), List.copyOf(suggestions));
    }

    private static String optionOf(GameMode mode) {
        return switch (mode) {
            case SURVIVAL -> "sobrevivencia";
            case CREATIVE -> "criativo";
            case ADVENTURE -> "aventura";
            case SPECTATOR -> "espectador";
        };
    }

    public Optional<GameMode> resolve(String input) {
        return Optional.ofNullable(this.shortcuts.get(input.trim().toLowerCase(Locale.ROOT)));
    }
}
