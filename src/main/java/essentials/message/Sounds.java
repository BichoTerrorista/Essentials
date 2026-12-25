package essentials.message;

import java.util.Locale;
import java.util.Optional;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;

/** Sound names as written in the configuration files. */
public final class Sounds {

    private Sounds() {
    }

    /**
     * Takes "ENTITY_ENDERMAN_TELEPORT" as well as "minecraft:entity.enderman.teleport".
     *
     * @return the name the client knows, or empty when there is no such sound
     */
    public static Optional<String> find(String written) {
        String wanted = written.trim().toLowerCase(Locale.ROOT);
        if (wanted.contains(".") || wanted.contains(":")) {
            return NamespacedKey.fromString(wanted) == null ? Optional.empty() : Optional.of(wanted);
        }
        return Registry.SOUNDS.stream()
                .map(Keyed::getKey)
                .filter(key -> key.getKey().replace('.', '_').equals(wanted))
                .findFirst()
                .map(NamespacedKey::toString);
    }
}
