package com.sk89q.worldguard;

import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import java.util.List;

/** Stands in for the real plugin, with only what the hook calls. */
public final class WorldGuard {

    /** Regions that the next query finds. */
    public static List<ProtectedRegion> regions = List.of();
    /** How many times the plugin itself was looked up. */
    public static int lookups;

    private static final WorldGuard INSTANCE = new WorldGuard();

    public static WorldGuard getInstance() {
        lookups++;
        return INSTANCE;
    }

    public Platform getPlatform() {
        return new Platform();
    }

    public static final class Platform {
        public Container getRegionContainer() {
            return new Container();
        }
    }

    public static final class Container {
        public Query createQuery() {
            return new Query();
        }
    }

    public static final class Query {
        public Iterable<ProtectedRegion> getApplicableRegions(com.sk89q.worldedit.util.Location place) {
            return regions;
        }
    }
}
