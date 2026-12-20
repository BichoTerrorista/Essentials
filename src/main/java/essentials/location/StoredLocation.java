package essentials.location;

import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;

/** A position that can be saved to YAML and survives its world not being loaded. */
public record StoredLocation(String world, double x, double y, double z, float yaw, float pitch) {

    public static StoredLocation of(Location location) {
        return new StoredLocation(location.getWorld().getKey().toString(), location.getX(), location.getY(),
                location.getZ(), location.getYaw(), location.getPitch());
    }

    /** @return empty when the section has no world */
    public static Optional<StoredLocation> read(ConfigurationSection yaml) {
        String world = yaml.getString("mundo");
        return world == null ? Optional.empty() : Optional.of(new StoredLocation(world,
                yaml.getDouble("x"), yaml.getDouble("y"), yaml.getDouble("z"),
                (float) yaml.getDouble("yaw"), (float) yaml.getDouble("pitch")));
    }

    public void write(ConfigurationSection yaml) {
        yaml.set("mundo", this.world);
        yaml.set("x", this.x);
        yaml.set("y", this.y);
        yaml.set("z", this.z);
        yaml.set("yaw", this.yaw);
        yaml.set("pitch", this.pitch);
    }

    /** Empty when the world is not loaded. */
    public Optional<Location> toLocation() {
        NamespacedKey key = NamespacedKey.fromString(this.world);
        World loaded = key == null ? null : Bukkit.getWorld(key);
        return loaded == null
                ? Optional.empty()
                : Optional.of(new Location(loaded, this.x, this.y, this.z, this.yaw, this.pitch));
    }
}
