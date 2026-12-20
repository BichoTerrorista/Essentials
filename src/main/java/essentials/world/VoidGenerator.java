package essentials.world;

import java.util.List;
import java.util.Random;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Empty world: no terrain, caves, structures, mobs or decoration, only plains as the biome and a
 * block at the spawn point.
 * Used by worlds created with the generator "Essentials" (Multiverse {@code -g Essentials}, or bukkit.yml).
 */
public final class VoidGenerator extends ChunkGenerator {

    private static final BiomeProvider PLAINS = new BiomeProvider() {
        @Override
        public @NotNull Biome getBiome(@NotNull WorldInfo info, int x, int y, int z) {
            return Biome.PLAINS;
        }

        @Override
        public @NotNull List<Biome> getBiomes(@NotNull WorldInfo info) {
            return List.of(Biome.PLAINS);
        }
    };

    /** The glass is under the spawn point (y 64), so that whoever arrives has something to stand on. */
    private static final int PLATFORM_Y = 63;

    @Override
    public void generateSurface(@NotNull WorldInfo info, @NotNull Random random, int chunkX, int chunkZ,
            @NotNull ChunkData data) {
        if (chunkX == 0 && chunkZ == 0) {
            data.setBlock(0, PLATFORM_Y, 0, Material.GLASS);
        }
    }

    @Override
    public @Nullable BiomeProvider getDefaultBiomeProvider(@NotNull WorldInfo info) {
        return PLAINS;
    }

    @Override
    public @Nullable Location getFixedSpawnLocation(@NotNull World world, @NotNull Random random) {
        return new Location(world, 0.5, 64, 0.5);
    }
}
