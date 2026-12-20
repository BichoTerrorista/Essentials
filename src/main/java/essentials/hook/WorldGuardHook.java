package essentials.hook;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import org.bukkit.Location;
import org.bukkit.plugin.Plugin;
import org.slf4j.Logger;

/** Names of the WorldGuard regions at a place, reached without compiling against it. */
public final class WorldGuardHook implements Function<Location, Set<String>> {

    /** What a place outside every region counts as. */
    private static final String GLOBAL = "__global__";

    private final ClassLoader loader;
    private final Logger logger;
    private volatile boolean broken;

    public WorldGuardHook(Plugin worldGuard, Logger logger) {
        this.loader = worldGuard.getClass().getClassLoader();
        this.logger = logger;
    }

    @Override
    public Set<String> apply(Location location) {
        if (this.broken) {
            return Set.of();
        }
        try {
            Class<?> entry = Class.forName("com.sk89q.worldguard.WorldGuard", true, this.loader);
            Object guard = entry.getMethod("getInstance").invoke(null);
            Method platform = entry.getMethod("getPlatform");
            Method container = platform.getReturnType().getMethod("getRegionContainer");
            Method query = container.getReturnType().getMethod("createQuery");
            Class<?> adapter = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter", true, this.loader);
            Method adapt = adapter.getMethod("adapt", Location.class);
            Method applicable = query.getReturnType().getMethod("getApplicableRegions", adapt.getReturnType());

            Object regions = applicable.invoke(
                    query.invoke(container.invoke(platform.invoke(guard))), adapt.invoke(null, location));
            Set<String> names = new HashSet<>();
            for (Object region : (Iterable<?>) regions) {
                String id = (String) region.getClass().getMethod("getId").invoke(region);
                names.add(id.toLowerCase(Locale.ROOT));
            }
            return names.isEmpty() ? Set.of(GLOBAL) : names;
        } catch (ReflectiveOperationException | RuntimeException exception) {
            // Once: this runs on every step of a flying player.
            this.broken = true;
            this.logger.error("Could not read WorldGuard regions; \"Regiao voar proibidos\" is off.", exception);
            return Set.of();
        }
    }
}
