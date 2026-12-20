package essentials.spawn;

import essentials.location.StoredLocation;
import java.io.File;
import java.io.IOException;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** The server spawn, kept in memory and stored under "spawn" in {@code locations.yml}. */
public final class SpawnService {

    private final JavaPlugin plugin;
    private final File file;
    /** The file of earlier versions, with the same keys at the root. */
    private final File oldFile;
    private volatile StoredLocation point;
    private boolean unsaved;

    public SpawnService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "locations.yml");
        this.oldFile = new File(plugin.getDataFolder(), "spawn-local.yml");
    }

    /** Reads the file; call once on startup. */
    public void load() {
        if (this.file.exists()) {
            ConfigurationSection spawn =
                    YamlConfiguration.loadConfiguration(this.file).getConfigurationSection("spawn");
            this.point = spawn == null ? null : StoredLocation.read(spawn).orElse(null);
        } else if (this.oldFile.exists()) {
            this.point = StoredLocation.read(YamlConfiguration.loadConfiguration(this.oldFile)).orElse(null);
            synchronized (this) {
                this.unsaved = this.point != null;
            }
            save();
            // Kept when the new file could not be written.
            if (this.file.exists() && !this.oldFile.delete()) {
                this.plugin.getSLF4JLogger().warn("Could not delete {}.", this.oldFile);
            }
        }
    }

    /** Empty when /setspawn was never used or its world is not loaded. */
    public Optional<Location> location() {
        return Optional.ofNullable(this.point).flatMap(StoredLocation::toLocation);
    }

    public void set(Location location) {
        synchronized (this) {
            this.point = StoredLocation.of(location);
            this.unsaved = true;
        }
        this.plugin.getServer().getAsyncScheduler().runDelayed(this.plugin, task -> save(), 50, TimeUnit.MILLISECONDS);
    }

    /** Writes a pending change; also called on shutdown in case the async task never ran. */
    public synchronized void save() {
        StoredLocation current = this.point;
        if (!this.unsaved || current == null) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(this.file);
        current.write(yaml.createSection("spawn"));
        try {
            yaml.save(this.file);
            this.unsaved = false;
        } catch (IOException exception) {
            this.plugin.getSLF4JLogger().error("Could not save the spawn location.", exception);
        }
    }
}
