package essentials.config;

import essentials.storage.SafeFiles;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.slf4j.Logger;

/**
 * The files that the plugin itself makes, one per warp or kit, written with the comments and layout of a
 * model of the jar. The options are all at the root of the file.
 */
public final class CommentedFile {

    /** In the language in use. */
    private final String model;
    private final Dictionary dictionary;

    private CommentedFile(String model, Dictionary dictionary) {
        this.model = model;
        this.dictionary = dictionary;
    }

    public static CommentedFile kit(JavaPlugin plugin) {
        String path = "modelos/kit.yml";
        return new CommentedFile(YamlFiles.bundled(plugin, path), Dictionary.of(plugin, path));
    }

    public static CommentedFile warp(JavaPlugin plugin) {
        String path = "modelos/warp.yml";
        return new CommentedFile(YamlFiles.bundled(plugin, path), Dictionary.withValuesOf(
                plugin, path, Dictionary.of(plugin, "comandos/warp.yml"), "modelo"));
    }

    /** Reads a file written in any language, with the Portuguese names of the options. */
    public YamlConfiguration read(File file) throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(file);
        return this.dictionary.canonical(yaml);
    }

    /** @return the name in the language in use of an option, from the Portuguese one */
    public String option(String name) {
        return this.dictionary.active(name);
    }

    /**
     * Writes the values. A file that already has comments keeps its own, with only the values changed.
     *
     * @param options Portuguese name and value of every option of the model, except the ones that the file
     *                must not have
     */
    public void write(Path file, Map<String, Object> options) throws IOException {
        Map<String, Object> values = new LinkedHashMap<>();
        options.forEach((name, value) -> values.put(option(name), value));
        String text = null;
        if (Files.exists(file)) {
            String current = inLanguage(Files.readString(file));
            text = commented(current) ? fill(MissingOptions.add(current, this.model, Set.of()).text(), values) : null;
        }
        SafeFiles.write(file, text != null && has(text, values) ? text : fromModel(values));
    }

    private String fromModel(Map<String, Object> values) {
        String text = this.model;
        for (String key : parse(this.model).getKeys(false)) {
            if (!values.containsKey(key)) {
                text = without(text, key);
            }
        }
        return fill(text, values);
    }

    private String inLanguage(String text) {
        try {
            return this.dictionary.convert(text);
        } catch (RuntimeException exception) {
            // Not valid: written again from the model.
            return text;
        }
    }

    /**
     * Writes the files of a folder in the language in use, and gives the comments to the ones that have
     * none, as earlier versions wrote them. One with an option that is not in the model, or that would not
     * read the same, is left as it is.
     */
    public void update(File folder, Logger logger) {
        File[] files = folder.listFiles((directory, name) -> name.endsWith(".yml"));
        Set<String> known = parse(this.model).getKeys(false);
        int changed = 0;
        for (File file : Objects.requireNonNullElse(files, new File[0])) {
            try {
                String before = Files.readString(file.toPath());
                String text = this.dictionary.convert(before);
                if (!text.equals(before)) {
                    SafeFiles.write(file.toPath(), text);
                    changed++;
                }
                if (commented(text)) {
                    continue;
                }
                Map<String, Object> values = new LinkedHashMap<>(parse(text).getValues(false));
                if (values.isEmpty() || !known.containsAll(values.keySet())) {
                    continue;
                }
                String updated = fromModel(values);
                if (has(updated, values) && parse(updated).getKeys(false).equals(values.keySet())) {
                    SafeFiles.write(file.toPath(), updated);
                    if (text.equals(before)) {
                        changed++;
                    }
                }
            } catch (IOException | RuntimeException exception) {
                // Whoever uses the file reports what is wrong with it.
                logger.warn(Language.of("{}/{} ficou como estava ({}).", "{}/{} was left as it is ({})."), folder.getName(), file.getName(),
                        exception.getClass().getSimpleName());
            }
        }
        if (changed > 0) {
            logger.info(Language.of("{} arquivos de {} atualizados: comentários e nomes das opções, com os mesmos valores.",
                    "{} files of {} updated: comments and names of the options, with the same values."),
                    changed, folder.getName());
        }
    }

    private static boolean commented(String text) {
        return text.lines().anyMatch(line -> line.stripLeading().startsWith("#"));
    }

    private static String fill(String text, Map<String, Object> values) {
        String filled = text;
        for (Map.Entry<String, Object> value : values.entrySet()) {
            filled = YamlText.set(filled, value.getKey(), value.getValue());
        }
        return filled;
    }

    private static boolean has(String text, Map<String, Object> values) {
        YamlConfiguration yaml;
        try {
            yaml = parse(text);
        } catch (IllegalStateException exception) {
            return false;
        }
        // As text: a small number is an Integer when read, even if it was a Long.
        return values.entrySet().stream()
                .allMatch(value -> String.valueOf(value.getValue()).equals(String.valueOf(yaml.get(value.getKey()))));
    }

    /** Takes out an option, with the comments right above it and one blank line. */
    private static String without(String text, String key) {
        List<String> lines = new ArrayList<>(List.of(text.split("\n", -1)));
        for (int line = 0; line < lines.size(); line++) {
            if (lines.get(line).startsWith(key + ":")) {
                int start = line;
                while (start > 0 && lines.get(start - 1).startsWith("#")) {
                    start--;
                }
                int end = line + 1 < lines.size() && lines.get(line + 1).isBlank() ? line + 2 : line + 1;
                lines.subList(start, end).clear();
                break;
            }
        }
        return String.join("\n", lines);
    }

    private static YamlConfiguration parse(String text) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(text);
        } catch (InvalidConfigurationException exception) {
            throw new IllegalStateException(exception.getMessage(), exception);
        }
        return yaml;
    }
}
