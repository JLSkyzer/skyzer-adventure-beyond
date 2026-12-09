package fr.eriniumgroup.skyzer.spawn.site;

import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

/** Hauteur et biome du monde lus sur le générateur, sans jamais générer ni charger de chunk. */
public final class WorldSamplers {

    private WorldSamplers() {}

    /** Y du dernier bloc solide : {@code getBaseHeight(WORLD_SURFACE_WG) − 1}. */
    public static HeightSampler heights(ServerLevel level) {
        ChunkGenerator gen = level.getChunkSource().getGenerator();
        RandomState rs = level.getChunkSource().randomState();
        return (x, z) -> gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, rs) - 1;
    }

    /** Biome au niveau de la mer : océan, océan profond ou rivière. */
    public static BiomeSampler water(ServerLevel level) {
        ChunkGenerator gen = level.getChunkSource().getGenerator();
        RandomState rs = level.getChunkSource().randomState();
        int sea = gen.getSeaLevel();
        return (x, z) -> {
            var biome = gen.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(sea), QuartPos.fromBlock(z), rs.sampler());
            return biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN) || biome.is(BiomeTags.IS_RIVER);
        };
    }
}
