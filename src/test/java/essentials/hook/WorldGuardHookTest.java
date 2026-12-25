package essentials.hook;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import java.util.List;
import java.util.Set;
import org.bukkit.Location;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.slf4j.LoggerFactory;

class WorldGuardHookTest {

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void readsTheRegionsAndLooksThePluginUpOnce() {
        WorldGuardHook hook = new WorldGuardHook(MockBukkit.createMockPlugin(), LoggerFactory.getLogger("test"));
        Location place = new Location(null, 0, 0, 0);
        assertEquals(Set.of("__global__"), hook.apply(place));
        WorldGuard.regions = List.of(new ProtectedRegion("Arena"), new ProtectedRegion("pvp"));
        assertEquals(Set.of("arena", "pvp"), hook.apply(place));
        assertEquals(1, WorldGuard.lookups);
    }
}
