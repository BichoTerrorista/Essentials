package essentials.config;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** Reads the plugin's YAML files. */
public final class YamlFiles {

    private YamlFiles() {
    }

    /**
     * Loads a file from the data folder, creating it from the jar on first use. Options added by
     * a newer version of the plugin are written into the existing file, keeping its values.
     *
     * @param path resource path inside the jar, e.g. {@code comandos/gm.yml}
     * @throws IllegalStateException when the file is not valid YAML
     */
    public static YamlConfiguration load(JavaPlugin plugin, String path) {
        File file = new File(plugin.getDataFolder(), path);
        if (!file.exists()) {
            plugin.saveResource(path, false);
        }

        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (IOException | InvalidConfigurationException exception) {
            throw new IllegalStateException(path + " is invalid: " + exception.getMessage(), exception);
        }

        InputStream bundled = plugin.getResource(path);
        if (bundled == null) {
            return yaml;
        }
        YamlConfiguration defaults;
        try (Reader reader = new InputStreamReader(bundled, StandardCharsets.UTF_8)) {
            defaults = YamlConfiguration.loadConfiguration(reader);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read bundled " + path, exception);
        }

        if (addMissing(yaml, defaults)) {
            try {
                yaml.save(file);
            } catch (IOException exception) {
                plugin.getSLF4JLogger().warn("Could not add the new options to {}", path, exception);
            }
        }
        yaml.setDefaults(defaults);
        return yaml;
    }

    /**
     * Like {@link #load}, but never writes options back: for files whose entries the admin adds and
     * removes at will.
     */
    public static YamlConfiguration loadAsWritten(JavaPlugin plugin, String path) {
        File file = new File(plugin.getDataFolder(), path);
        if (!file.exists()) {
            plugin.saveResource(path, false);
        }
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(file);
        } catch (IOException | InvalidConfigurationException exception) {
            throw new IllegalStateException(path + " is invalid: " + exception.getMessage(), exception);
        }
        return yaml;
    }

    private static boolean addMissing(YamlConfiguration yaml, YamlConfiguration defaults) {
        boolean changed = false;
        // getKeys(true) lists a section before its children.
        for (String key : defaults.getKeys(true)) {
            if (yaml.contains(key, true)) {
                continue;
            }
            if (defaults.isConfigurationSection(key)) {
                yaml.createSection(key);
            } else {
                yaml.set(key, defaults.get(key));
            }
            yaml.setComments(key, defaults.getComments(key));
            changed = true;
        }
        return changed;
    }
}
