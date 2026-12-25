package essentials.config;

import essentials.storage.SafeFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Puts what the server had in comandos/spawn.yml and comandos/setspawn.yml, one command each, in the sections
 * of the spawn.yml that has all the commands of the spawn.
 */
public final class SpawnFiles {

    private static final String SPAWN = "comandos/spawn.yml";
    private static final String SET_SPAWN = "comandos/setspawn.yml";

    private SpawnFiles() {
    }

    /**
     * Call before the commands are read, when the files are already in the folder of the language in use.
     *
     * @throws IllegalStateException when a file is not valid YAML or could not be written. Going on would
     *                               lose the values that the server had in it
     */
    public static void update(JavaPlugin plugin) {
        Path root = plugin.getDataFolder().toPath();
        Path spawn = root.resolve(Language.file(SPAWN));
        Path setSpawn = root.resolve(Language.file(SET_SPAWN));
        try {
            String own = Files.exists(spawn) ? Files.readString(spawn) : "";
            YamlConfiguration yaml = YamlFiles.parse(Language.file(SPAWN), own);
            boolean current = yaml.getKeys(false).stream().anyMatch(name -> name.contains("spawn"));
            boolean flat = !current && !yaml.getKeys(false).isEmpty();
            boolean separate = Files.exists(setSpawn);
            if (current && separate) {
                plugin.getSLF4JLogger().warn(Language.of(
                        "{} não é usado: o comando agora fica em {}. Pode apagar.",
                        "{} is not used: the command is now in {}. You can delete it."),
                        Language.file(SET_SPAWN), Language.file(SPAWN));
            }
            if (current || !flat && !separate) {
                return;
            }
            Dictionary dictionary = Dictionary.of(plugin, SPAWN);
            Map<String, Object> values = new LinkedHashMap<>();
            if (flat) {
                values.putAll(values(dictionary, "spawn", SPAWN, own));
            }
            if (separate) {
                values.putAll(values(dictionary, "setspawn", SET_SPAWN, Files.readString(setSpawn)));
            }
            SafeFiles.write(spawn, fill(plugin, dictionary, values));
            Files.deleteIfExists(setSpawn);
            plugin.getSLF4JLogger().info(Language.of(
                    "{} agora tem o /spawn, o /setspawn e o /setspawnvip, com os valores que você já tinha.",
                    "{} now has /spawn, /setspawn and /setvipspawn, with the values you already had."),
                    Language.file(SPAWN));
        } catch (IOException exception) {
            throw new IllegalStateException(Language.of("Não foi possível atualizar ", "Could not update ")
                    + Language.file(SPAWN) + ": " + exception.getMessage(), exception);
        }
    }

    /** What a file with one command says, as if it were a section: Portuguese path and value of each option. */
    private static Map<String, Object> values(Dictionary dictionary, String section, String path, String text) {
        // Reported with the name and lines of the file itself, not of the text below.
        YamlFiles.parse(Language.file(path), text);
        String body = text.startsWith("\uFEFF") ? text.substring(1) : text;
        String nested = section + ":\n" + body.replace("\r\n", "\n").indent(2);
        YamlConfiguration yaml = dictionary.canonical(YamlFiles.parse(Language.file(path), dictionary.convert(nested)));
        Map<String, Object> values = new LinkedHashMap<>();
        yaml.getValues(true).forEach((name, value) -> {
            if (!yaml.isConfigurationSection(name)) {
                values.put(name, value);
            }
        });
        return values;
    }

    private static String fill(JavaPlugin plugin, Dictionary dictionary, Map<String, Object> values) {
        String text = YamlFiles.bundled(plugin, SPAWN);
        YamlConfiguration known = dictionary.canonical(YamlFiles.parse(SPAWN, text));
        for (Map.Entry<String, Object> option : values.entrySet()) {
            Object value = option.getValue();
            if (!known.contains(option.getKey()) || value == null) {
                continue;
            }
            String name = dictionary.active(option.getKey());
            text = value instanceof List<?> list
                    ? YamlText.setInline(text, name, list.stream().map(String::valueOf).toList())
                    : YamlText.set(text, name, value);
        }
        YamlConfiguration written = dictionary.canonical(YamlFiles.parse(SPAWN, text));
        values.forEach((name, value) -> {
            if (known.contains(name) && value != null
                    && !String.valueOf(value).equals(String.valueOf(written.get(name)))) {
                throw new IllegalStateException(Language.file(SPAWN) + ": "
                        + Language.of("o valor mudaria: ", "the value would change: ") + name);
            }
        });
        return text;
    }
}
