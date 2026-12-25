package essentials.config;

import essentials.storage.SafeFiles;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Reads the plugin's YAML files. A file of an earlier version, or in the other language, never has to be
 * deleted: it is written in the language in use, the options it lacks are added, and what the server had
 * there stays as it was.
 *
 * <p>Paths and the names of the options are always the Portuguese ones here, whatever the language.
 */
public final class YamlFiles {

    /** What was read of a file: its values, and whether its text is in the language in use. */
    private record Loaded(YamlConfiguration yaml, boolean converted) {
    }

    private YamlFiles() {
    }

    /**
     * Loads a file from the data folder, creating it from the jar on first use and adding the
     * options it lacks.
     *
     * @param path Portuguese path, e.g. {@code comandos/gm.yml}
     * @throws IllegalStateException when the file is not valid YAML
     */
    public static YamlConfiguration load(JavaPlugin plugin, String path) {
        Dictionary dictionary = Dictionary.of(plugin, path);
        YamlConfiguration yaml = completed(plugin, path, dictionary);
        // Covers what could not be written into the file.
        yaml.setDefaults(dictionary.canonical(parse(path, bundled(plugin, path))));
        return yaml;
    }

    /** Like {@link #load}, but an option that is not in the file reads as absent. */
    public static YamlConfiguration loadCompleted(JavaPlugin plugin, String path) {
        return completed(plugin, path, Dictionary.of(plugin, path));
    }

    /** Adds nothing: for files made of nothing but entries that the admin adds and removes at will. */
    public static YamlConfiguration loadAsWritten(JavaPlugin plugin, String path) {
        Dictionary dictionary = Dictionary.of(plugin, path);
        return dictionary.canonical(read(plugin, path, dictionary).yaml());
    }

    /** Creates the file from the jar, in the language in use, when it does not exist. */
    public static void create(JavaPlugin plugin, String path) {
        File file = file(plugin, path);
        if (file.exists()) {
            return;
        }
        try {
            SafeFiles.write(file.toPath(), bundled(plugin, path));
        } catch (IOException exception) {
            throw new IllegalStateException(Language.of("Não foi possível criar ", "Could not create ")
                    + Language.file(path) + ": " + exception.getMessage(), exception);
        }
    }

    private static File file(JavaPlugin plugin, String path) {
        return new File(plugin.getDataFolder(), Language.file(path));
    }

    private static YamlConfiguration completed(JavaPlugin plugin, String path, Dictionary dictionary) {
        Loaded loaded = read(plugin, path, dictionary);
        // The options of a file that is still in the other language would all seem to be missing.
        return dictionary.canonical(loaded.converted()
                ? complete(plugin, path, loaded.yaml(), dictionary) : loaded.yaml());
    }

    private static Loaded read(JavaPlugin plugin, String path, Dictionary dictionary) {
        create(plugin, path);
        String name = Language.file(path);
        Path file = file(plugin, path).toPath();
        String text;
        try {
            text = Files.readString(file);
        } catch (IOException exception) {
            throw invalid(name, exception);
        }
        YamlConfiguration written = parse(name, text);
        try {
            String converted = dictionary.convert(text);
            if (converted.equals(text)) {
                return new Loaded(written, true);
            }
            YamlConfiguration yaml = parse(name, converted);
            SafeFiles.write(file, converted);
            return new Loaded(yaml, true);
        } catch (IOException | RuntimeException exception) {
            plugin.getSLF4JLogger().warn(Language.of(
                    "Não foi possível atualizar os nomes das opções de {}; o arquivo ficou como estava e continua funcionando.",
                    "Could not update the names of the options of {}; the file was left as it is and still works."),
                    name, exception);
            return new Loaded(written, false);
        }
    }

    private static YamlConfiguration complete(JavaPlugin plugin, String path, YamlConfiguration yaml,
            Dictionary dictionary) {
        String name = Language.file(path);
        Path file = file(plugin, path).toPath();
        try {
            MissingOptions.Result result = MissingOptions.add(
                    Files.readString(file), bundled(plugin, path), dictionary.entrySections(yaml));
            if (result.added().isEmpty()) {
                return yaml;
            }
            YamlConfiguration completed = parse(name, result.text());
            if (!keeps(completed, yaml)) {
                throw new IllegalStateException(
                        Language.of("os valores do arquivo mudariam", "the values of the file would change"));
            }
            SafeFiles.write(file, result.text());
            plugin.getSLF4JLogger().info(Language.of(
                    "{}: opções novas adicionadas, o resto foi mantido: {}",
                    "{}: new options added, the rest was kept: {}"), name, String.join(", ", result.added()));
            return completed;
        } catch (IOException | RuntimeException exception) {
            plugin.getSLF4JLogger().warn(Language.of(
                    "Não foi possível adicionar as opções novas em {}; o arquivo ficou como estava.",
                    "Could not add the new options to {}; it was left as it is."), name, exception);
            return yaml;
        }
    }

    private static boolean keeps(YamlConfiguration completed, YamlConfiguration original) {
        return original.getKeys(true).stream()
                .filter(key -> !original.isConfigurationSection(key))
                .allMatch(key -> Objects.equals(original.get(key), completed.get(key)));
    }

    static YamlConfiguration parse(String name, String text) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(text);
        } catch (InvalidConfigurationException exception) {
            throw invalid(name, exception);
        }
        return yaml;
    }

    private static IllegalStateException invalid(String name, Exception cause) {
        return new IllegalStateException(
                name + Language.of(" é inválido: ", " is invalid: ") + cause.getMessage(), cause);
    }

    /** The values of the file of the jar in the language in use. */
    public static YamlConfiguration loadBundled(JavaPlugin plugin, String path) {
        return Dictionary.of(plugin, path).canonical(parse(path, bundled(plugin, path)));
    }

    /** The file of the jar in the language in use. */
    public static String bundled(JavaPlugin plugin, String path) {
        return resource(plugin, Language.current().code(), Language.file(path));
    }

    /** @param set folder of "idiomas": the code of a language, or "antigo" for the names of earlier versions */
    static String resource(JavaPlugin plugin, String set, String path) {
        String full = "idiomas/" + set + "/" + path;
        try (InputStream input = Objects.requireNonNull(plugin.getResource(full), full)) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (IOException exception) {
            throw new IllegalStateException(full + ": " + exception.getMessage(), exception);
        }
    }

    /** The file of the jar as it was before the names were standardized. */
    public static String earlier(JavaPlugin plugin, String path) {
        return resource(plugin, "antigo", path);
    }
}
