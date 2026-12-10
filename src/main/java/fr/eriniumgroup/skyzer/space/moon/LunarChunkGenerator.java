package fr.eriniumgroup.skyzer.space.moon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.SpaceContent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/** Générateur simple de la lune skyzéenne : colonnes calculées par {@link LunarTerrain}, sans carvers ni eau. */
public class LunarChunkGenerator extends ChunkGenerator {

    public static final Codec<LunarChunkGenerator> CODEC = RecordCodecBuilder.create(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource)
    ).apply(i, LunarChunkGenerator::new));

    private volatile Cached cached;

    private record Cached(RandomState state, LunarTerrain terrain, long seed) {}

    public LunarChunkGenerator(BiomeSource biomeSource) {
        super(biomeSource);
    }

    private Cached cached(RandomState state) {
        Cached c = cached;
        if (c == null || c.state() != state) {
            long seed = state.getOrCreateRandomFactory(SkyzerBeyond.id("lunar_terrain")).fromHashOf("terrain").nextLong();
            SimplexNoise noise = new SimplexNoise(RandomSource.create(seed));
            c = new Cached(state, new LunarTerrain(seed, LunarTerrain.Params.DEFAULT, noise::getValue), seed);
            cached = c;
        }
        return c;
    }

    @Override
    protected Codec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender, RandomState state,
                                                       StructureManager structures, ChunkAccess chunk) {
        Cached c = cached(state);
        LunarTerrain terrain = c.terrain();
        BlockState bedrock = Blocks.BEDROCK.defaultBlockState();
        BlockState deep = SpaceContent.LUNAR_DEEPSTONE.get().defaultBlockState();
        BlockState stone = SpaceContent.LUNAR_STONE.get().defaultBlockState();
        BlockState regolith = SpaceContent.LUNAR_REGOLITH.get().defaultBlockState();
        BlockState ore = SpaceContent.LUNAR_FUSIONITE_ORE.get().defaultBlockState();
        Heightmap ocean = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int minY = chunk.getMinBuildHeight();
        RandomSource random = RandomSource.create(c.seed() ^ chunk.getPos().toLong());
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = chunk.getPos().getMinBlockX() + dx;
                int z = chunk.getPos().getMinBlockZ() + dz;
                int h = Math.min(terrain.height(x, z), chunk.getMaxBuildHeight() - 1);
                LunarTerrain.Crater crater = terrain.craterAt(x, z);
                boolean rich = crater != null && crater.fusionite()
                        && Math.hypot(x - crater.cx(), z - crater.cz()) < 0.4 * crater.radius();
                for (int y = minY; y <= h; y++) {
                    BlockState s = y == minY ? bedrock : y <= 24 ? deep : y <= h - 4 ? stone : regolith;
                    if (rich && y >= h - 1 && random.nextFloat() < 0.18f) {
                        s = ore;
                    }
                    if (rich && Math.abs(x - crater.cx()) <= 1 && Math.abs(z - crater.cz()) <= 1
                            && Math.abs(y - (h - 20)) <= 1) {
                        s = ore;
                    }
                    chunk.setBlockState(pos.set(dx, y, dz), s, false);
                    ocean.update(dx, y, dz, s);
                    surface.update(dx, y, dz, s);
                }
            }
        }
        return CompletableFuture.completedFuture(chunk);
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
        return cached(state).terrain().height(x, z) + 1;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState state) {
        int h = cached(state).terrain().height(x, z);
        BlockState[] column = new BlockState[Math.max(0, h - level.getMinBuildHeight() + 1)];
        for (int i = 0; i < column.length; i++) {
            column[i] = SpaceContent.LUNAR_STONE.get().defaultBlockState();
        }
        return new NoiseColumn(level.getMinBuildHeight(), column);
    }

    @Override
    public void addDebugScreenInfo(List<String> lines, RandomState state, BlockPos pos) {
    }
}
