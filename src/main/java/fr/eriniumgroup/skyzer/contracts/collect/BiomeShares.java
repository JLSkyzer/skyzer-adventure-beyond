package fr.eriniumgroup.skyzer.contracts.collect;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Place que tient chaque biome autour du spawn, relevée dans la génération même : aucun chunk n'est chargé. */
final class BiomeShares {

    private static final int GRID = 64;
    private static final int STEP = 1024;
    /** Hauteurs relevées : la surface, puis les grottes. */
    private static final int[] HEIGHTS = {64, -30};

    private BiomeShares() {}

    static Map<String, Double> measure(MinecraftServer server, Set<String> dimensions) {
        Map<String, Double> out = new HashMap<>();
        for (ServerLevel level : server.getAllLevels()) {
            if (!dimensions.contains(level.dimension().location().toString())) {
                continue;
            }
            try {
                for (int y : HEIGHTS) {
                    if (y >= level.getMinBuildHeight()) {
                        layer(level, y).forEach((biome, n) -> out.merge(biome, n / (double) (GRID * GRID), Math::max));
                    }
                }
            } catch (RuntimeException | LinkageError e) {
                SkyzerBeyond.LOGGER.warn("[Contracts] could not measure the biomes of {}: {}",
                        level.dimension().location(), e.toString());
                level.getChunkSource().getGenerator().getBiomeSource().possibleBiomes().forEach(
                        h -> h.unwrapKey().ifPresent(k -> out.put(k.location().toString(), 1.0)));
            }
        }
        return out;
    }

    private static Map<String, Integer> layer(ServerLevel level, int y) {
        BiomeSource source = level.getChunkSource().getGenerator().getBiomeSource();
        Climate.Sampler sampler = level.getChunkSource().randomState().sampler();
        Map<String, Integer> out = new HashMap<>();
        for (int i = 0; i < GRID; i++) {
            for (int j = 0; j < GRID; j++) {
                int x = (i - GRID / 2) * STEP;
                int z = (j - GRID / 2) * STEP;
                source.getNoiseBiome(x >> 2, y >> 2, z >> 2, sampler).unwrapKey()
                        .ifPresent(k -> out.merge(k.location().toString(), 1, Integer::sum));
            }
        }
        return out;
    }
}
