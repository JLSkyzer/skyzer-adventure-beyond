package fr.eriniumgroup.skyzer.space.city.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.city.CityContent;
import fr.eriniumgroup.skyzer.space.city.block.LightBridgeSegmentBlock;
import fr.eriniumgroup.skyzer.space.city.layout.BridgeSpan;
import fr.eriniumgroup.skyzer.space.city.layout.CityBiomes;
import fr.eriniumgroup.skyzer.space.city.layout.CityLayout;
import fr.eriniumgroup.skyzer.space.city.layout.Island;
import fr.eriniumgroup.skyzer.space.city.layout.IslandField;
import fr.eriniumgroup.skyzer.space.city.quarter.CityState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import net.minecraft.util.RandomSource;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/** Îles flottantes sur le vide ({@link IslandField}) et ponts de lumière, sans bruit vanilla ni grottes. */
public class FrozenCityChunkGenerator extends ChunkGenerator {

    public static final Codec<FrozenCityChunkGenerator> CODEC = RecordCodecBuilder.create(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource)
    ).apply(i, FrozenCityChunkGenerator::new));

    private static final SimplexNoise GARDENS = new SimplexNoise(RandomSource.create(0x5ce7e1L));

    private volatile Cached cached;

    private record Cached(RandomState state, IslandField field) {}

    public FrozenCityChunkGenerator(BiomeSource biomeSource) {
        super(biomeSource);
    }

    private IslandField field(RandomState state) {
        Cached c = cached;
        if (c == null || c.state() != state) {
            long seed = state.getOrCreateRandomFactory(SkyzerBeyond.id("islands")).fromHashOf("seed").nextLong();
            c = new Cached(state, new IslandField(seed));
            cached = c;
        }
        return c.field();
    }

    @Override
    protected Codec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender, RandomState state,
                                                       StructureManager structures, ChunkAccess chunk) {
        IslandField field = field(state);
        int baseX = chunk.getPos().getMinBlockX();
        int baseZ = chunk.getPos().getMinBlockZ();
        // un chunk (16) tient dans une cellule (96) : le voisinage d'un coin vaut pour tout le chunk
        List<Island> islands = field.islandsNear(baseX, baseZ);
        Heightmap ocean = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockState stone = CityContent.SKYZER_STONE.get().defaultBlockState();
        BlockState cracked = CityContent.CRACKED_SKYZER_BRICKS.get().defaultBlockState();
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = baseX + dx;
                int z = baseZ + dz;
                int[] column = field.column(x, z, islands);
                if (column == null) {
                    continue;
                }
                CityBiomes biome = CityLayout.biomeAt(x, z, GARDENS.getValue(x / 256.0, z / 256.0));
                int top = Math.min(column[1], chunk.getMaxBuildHeight() - 1);
                for (int y = Math.max(column[0], chunk.getMinBuildHeight()); y <= top; y++) {
                    BlockState s = y >= top - 2 ? surfaceState(biome, x, z) : stone;
                    // briques fendues éparses, fonction de la position seule
                    if (biome == CityBiomes.COLLAPSED_QUARTERS && y == top && Math.floorMod(x * 7919 + z * 104729, 11) == 0) {
                        s = cracked;
                    }
                    chunk.setBlockState(pos.set(dx, y, dz), s, false);
                    ocean.update(dx, y, dz, s);
                    surface.update(dx, y, dz, s);
                }
            }
        }
        placeBridges(chunk, ocean, surface);
        return CompletableFuture.completedFuture(chunk);
    }

    private static BlockState surfaceState(CityBiomes biome, int x, int z) {
        return switch (biome) {
            case CITY_HEART -> CityContent.POLISHED_SKYZER_STONE.get().defaultBlockState();
            case COLLAPSED_QUARTERS -> CityContent.SKYZER_STONE.get().defaultBlockState();
            case FROZEN_GARDENS -> Blocks.SNOW_BLOCK.defaultBlockState();
            case FROST_ISLES -> Blocks.PACKED_ICE.defaultBlockState();
        };
    }

    /** Les segments sont posés éteints ou allumés selon l'instantané des ponts, jamais lu depuis la sauvegarde ici. */
    private static void placeBridges(ChunkAccess chunk, Heightmap ocean, Heightmap surface) {
        List<BridgeSpan> bridges = CityLayout.bridgesInChunk(chunk.getPos().x, chunk.getPos().z);
        if (bridges.isEmpty()) {
            return;
        }
        Set<String> lit = CityState.litSnapshot();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (BridgeSpan b : bridges) {
            BlockState segment = CityContent.LIGHT_BRIDGE_SEGMENT.get().defaultBlockState()
                    .setValue(LightBridgeSegmentBlock.LIT, lit.contains(b.id()));
            BlockState anchor = CityContent.LIGHT_BRIDGE_ANCHOR.get().defaultBlockState();
            for (int dx = 0; dx < 16; dx++) {
                for (int dz = 0; dz < 16; dz++) {
                    int x = chunk.getPos().getMinBlockX() + dx;
                    int z = chunk.getPos().getMinBlockZ() + dz;
                    if (b.contains(x, b.y(), z)) {
                        BlockState s = b.isAnchorEnd(x, z) ? anchor : segment;
                        chunk.setBlockState(pos.set(dx, b.y(), dz), s, false);
                        ocean.update(dx, b.y(), dz, s);
                        surface.update(dx, b.y(), dz, s);
                    }
                }
            }
        }
    }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState state, ChunkAccess chunk) {
    }

    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState state, BiomeManager biomes,
                             StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step) {
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
    }

    @Override
    public int getGenDepth() {
        return 320;
    }

    @Override
    public int getSeaLevel() {
        return 0;
    }

    @Override
    public int getMinY() {
        return 0;
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState state) {
        int[] column = field(state).column(x, z);
        return column == null ? level.getMinBuildHeight() : column[1] + 1;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState state) {
        int[] column = field(state).column(x, z);
        if (column == null) {
            return new NoiseColumn(level.getMinBuildHeight(), new BlockState[0]);
        }
        int bottom = Math.max(column[0], level.getMinBuildHeight());
        BlockState[] states = new BlockState[Math.max(0, column[1] - bottom + 1)];
        java.util.Arrays.fill(states, CityContent.SKYZER_STONE.get().defaultBlockState());
        return new NoiseColumn(bottom, states);
    }

    @Override
    public void addDebugScreenInfo(List<String> lines, RandomState state, BlockPos pos) {
    }
}
