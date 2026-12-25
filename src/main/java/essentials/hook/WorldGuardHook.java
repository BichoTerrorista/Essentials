package essentials.hook;

import essentials.config.Language;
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

    /** What is called on every step, looked up only once. */
    private record Access(Object container, Method query, Method adapt, Method applicable, Method id) {

        private static Access of(ClassLoader loader) throws ReflectiveOperationException {
            Class<?> entry = Class.forName("com.sk89q.worldguard.WorldGuard", true, loader);
            Method platform = entry.getMethod("getPlatform");
            Method container = platform.getReturnType().getMethod("getRegionContainer");
            Method query = container.getReturnType().getMethod("createQuery");
            Method adapt = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter", true, loader)
                    .getMethod("adapt", Location.class);
            return new Access(container.invoke(platform.invoke(entry.getMethod("getInstance").invoke(null))),
                    query, adapt, query.getReturnType().getMethod("getApplicableRegions", adapt.getReturnType()),
                    Class.forName("com.sk89q.worldguard.protection.regions.ProtectedRegion", true, loader)
                            .getMethod("getId"));
        }
    }

    private final ClassLoader loader;
    private final Logger logger;
    private volatile Access access;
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
            Access found = this.access;
            if (found == null) {
                found = Access.of(this.loader);
                this.access = found;
            }
            Object regions = found.applicable.invoke(
                    found.query.invoke(found.container), found.adapt.invoke(null, location));
            Set<String> names = new HashSet<>();
            for (Object region : (Iterable<?>) regions) {
                names.add(((String) found.id.invoke(region)).toLowerCase(Locale.ROOT));
            }
            return names.isEmpty() ? Set.of(GLOBAL) : names;
        } catch (ReflectiveOperationException | RuntimeException exception) {
            // Once: this runs on every step of a flying player.
            this.broken = true;
            this.logger.error(Language.of("Não foi possível ler as regiões do WorldGuard; \"voar-regioes-proibidas\" está desligado.",
                    "Could not read WorldGuard regions; \"fly-blocked-regions\" is off."), exception);
            return Set.of();
        }
    }
}
