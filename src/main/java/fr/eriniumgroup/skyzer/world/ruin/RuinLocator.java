package fr.eriniumgroup.skyzer.world.ruin;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiPredicate;

/**
 * Petites et moyennes Ruines les plus proches, sans générer ni charger un chunk : grille de
 * {@code random_spread}, biome au centre, puis présence (comme {@code /locate} : un chunk déjà généré sans la Ruine
 * est écarté) sur {@link #MAX_FULL_CHECKS} candidats au plus.
 */
public final class RuinLocator {

    public static final String[] FAMILIES = {"seve", "engrenage", "etoiles"};
    private static final String[] SIZES = {"small", "medium"};
    private static final int RINGS = 3;
    private static final int MAX_FULL_CHECKS = 24;

    /** Un chunk quelconque d'une case de la grille (son coin). */
    public record Cell(int chunkX, int chunkZ) {}

    public record Found(RuinKey key, String family, BlockPos pos) {}

    private record Candidate(String family, Structure structure, RandomSpreadStructurePlacement placement,
                             ChunkPos chunk, double distance) {}

    private RuinLocator() {}

    /** Cases de la grille autour de l'origine, la case d'origine d'abord puis les plus proches. */
    public static List<Cell> cells(int originChunkX, int originChunkZ, int spacing, int rings) {
        int baseX = Math.floorDiv(originChunkX, spacing), baseZ = Math.floorDiv(originChunkZ, spacing);
        List<int[]> deltas = new ArrayList<>();
        for (int dx = -rings; dx <= rings; dx++) {
            for (int dz = -rings; dz <= rings; dz++) {
                deltas.add(new int[]{dx, dz});
            }
        }
        deltas.sort(Comparator.comparingInt(d -> d[0] * d[0] + d[1] * d[1]));
        return deltas.stream().map(d -> new Cell((baseX + d[0]) * spacing, (baseZ + d[1]) * spacing)).toList();
    }

    /** Les {@code limit} plus proches, dans l'ordre ; déjà visitées ou non : cela dépend du joueur. */
    public static List<Found> nearest(ServerLevel level, BlockPos from, int limit) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        return nearest(level, from, limit,
                (structure, chunk) -> structure.biomes().contains(generator.getBiomeSource().getNoiseBiome(
                        QuartPos.fromBlock(chunk.getMiddleBlockX()), QuartPos.fromBlock(level.getSeaLevel()),
                        QuartPos.fromBlock(chunk.getMiddleBlockZ()), random.sampler())),
                (structure, chunk) -> level.structureManager().checkStructurePresence(chunk, structure, false)
                        != StructureCheckResult.START_NOT_PRESENT);
    }

    /**
     * Même recherche, biome et présence fournis par l'appelant : le monde plat des GameTests n'a aucun biome de Ruine.
     */
    public static List<Found> nearest(ServerLevel level, BlockPos from, int limit, BiPredicate<Structure, ChunkPos> biomeFits,
                                      BiPredicate<Structure, ChunkPos> present) {
        var access = level.registryAccess();
        var sets = access.registryOrThrow(Registries.STRUCTURE_SET);
        var structures = access.registryOrThrow(Registries.STRUCTURE);
        ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
        ChunkPos origin = new ChunkPos(from);
        List<Candidate> candidates = new ArrayList<>();
        for (String family : FAMILIES) {
            for (String size : SIZES) {
                StructureSet set = sets.get(SkyzerBeyond.id("ruins_" + family + "_" + size));
                Structure structure = structures.get(SkyzerBeyond.id("ruins/" + family + "/" + size));
                if (set == null || structure == null
                        || !(set.placement() instanceof RandomSpreadStructurePlacement placement)) {
                    continue;
                }
                for (Cell cell : cells(origin.x, origin.z, placement.spacing(), RINGS)) {
                    ChunkPos chunk = placement.getPotentialStructureChunk(state.getLevelSeed(), cell.chunkX(), cell.chunkZ());
                    double dx = chunk.getMiddleBlockX() - from.getX(), dz = chunk.getMiddleBlockZ() - from.getZ();
                    candidates.add(new Candidate(family, structure, placement, chunk, dx * dx + dz * dz));
                }
            }
        }
        candidates.sort(Comparator.comparingDouble(Candidate::distance));
        List<Found> out = new ArrayList<>();
        int checks = 0;
        for (Candidate c : candidates) {
            if (!c.placement().isStructureChunk(state, c.chunk().x, c.chunk().z)
                    || !biomeFits.test(c.structure(), c.chunk())) {
                continue;
            }
            if (out.size() >= limit || ++checks > MAX_FULL_CHECKS) {
                break;
            }
            if (present.test(c.structure(), c.chunk())) {
                BlockPos pos = new BlockPos(c.chunk().getMiddleBlockX(), from.getY(), c.chunk().getMiddleBlockZ());
                out.add(new Found(new RuinKey(level.dimension(), c.chunk()), c.family(), pos));
            }
        }
        return out;
    }
}
