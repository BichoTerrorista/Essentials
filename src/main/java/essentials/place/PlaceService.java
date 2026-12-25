package essentials.place;

import essentials.command.CommandConfig;
import essentials.config.FileLayout;
import essentials.config.Language;
import essentials.location.StoredLocation;
import essentials.storage.SafeFiles;
import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** The spawns and the shops, kept in memory and stored in {@code dados/locations.yml}, one section each. */
public final class PlaceService {

    private final JavaPlugin plugin;
    private final File file;
    /** The file of earlier versions, with only the spawn and its keys at the root. */
    private final File oldFile;
    private final Map<Place, StoredLocation> points = new ConcurrentHashMap<>();
    private volatile String vipPermission = "";
    private boolean unsaved;

    public PlaceService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), Language.file(FileLayout.LOCATIONS));
        this.oldFile = new File(plugin.getDataFolder(), "spawn-local.yml");
    }

    /** Reads the file; call once on startup. */
    public void load() {
        if (this.file.exists()) {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(this.file);
            for (Place place : Place.values()) {
                ConfigurationSection section = yaml.getConfigurationSection(place.key());
                if (section != null) {
                    StoredLocation.read(section).ifPresent(point -> this.points.put(place, point));
                }
            }
        } else if (this.oldFile.exists()) {
            StoredLocation.read(YamlConfiguration.loadConfiguration(this.oldFile)).ifPresent(point -> {
                this.points.put(Place.SPAWN, point);
                synchronized (this) {
                    this.unsaved = true;
                }
            });
            save();
            // Kept when the new file could not be written.
            if (this.file.exists() && !this.oldFile.delete()) {
                this.plugin.getSLF4JLogger().warn(Language.of("Não foi possível apagar {}.",
                        "Could not delete {}."), this.oldFile);
            }
        }
    }

    /** @param permission who goes to the VIP spawn; empty = everyone */
    public void vipPermission(String permission) {
        this.vipPermission = permission;
    }

    /** The spawn of this player: the VIP one when it can be used and is for them, or else the normal one. */
    public Place spawnOf(Player player) {
        return CommandConfig.allowed(player, this.vipPermission) && location(Place.VIP_SPAWN).isPresent()
                ? Place.VIP_SPAWN : Place.SPAWN;
    }

    /** Empty when it was never set or its world is not loaded. */
    public Optional<Location> location(Place place) {
        return Optional.ofNullable(this.points.get(place)).flatMap(StoredLocation::toLocation);
    }

    public void set(Place place, Location location) {
        synchronized (this) {
            this.points.put(place, StoredLocation.of(location));
            this.unsaved = true;
        }
        this.plugin.getServer().getAsyncScheduler().runDelayed(this.plugin, task -> save(), 50, TimeUnit.MILLISECONDS);
    }

    /** Writes a pending change; also called on shutdown in case the async task never ran. */
    public synchronized void save() {
        if (!this.unsaved) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(this.file);
        this.points.forEach((place, point) -> point.write(yaml.createSection(place.key())));
        try {
            SafeFiles.write(this.file.toPath(), yaml.saveToString());
            this.unsaved = false;
        } catch (IOException exception) {
            this.plugin.getSLF4JLogger().error(Language.of("Não foi possível salvar o local do spawn ou da loja.",
                    "Could not save the location of the spawn or the shop."), exception);
        }
    }
}
