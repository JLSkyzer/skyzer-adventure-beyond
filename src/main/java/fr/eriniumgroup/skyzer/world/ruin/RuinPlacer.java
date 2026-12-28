package fr.eriniumgroup.skyzer.world.ruin;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.domain.DomainIndex;
import fr.eriniumgroup.skyzer.protection.zone.ZoneFlag;
import fr.eriniumgroup.skyzer.protection.zone.ZoneService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.Optional;

/**
 * Pose un grand complexe dans un monde déjà créé, au plus près du point demandé. Il est inscrit dans ses chunks comme
 * s'il était né avec eux : coffres, Gardien, rumeurs et Boussole le reconnaissent.
 */
public final class RuinPlacer {

    /** Chunks essayés autour du point demandé : la pente ou un voisin peuvent refuser l'endroit exact. */
    static final int REACH = 6;

    public enum Refusal { NO_SPOT, OCCUPIED }

    public record Outcome(Optional<BlockPos> placed, Refusal refusal) {}

    private RuinPlacer() {}

    public static Outcome placeComplex(ServerLevel level, String family, BlockPos near) {
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(SkyzerBeyond.id("ruins/" + family + "/complex"));
        ChunkPos centre = new ChunkPos(near);
        boolean occupied = false;
        if (structure != null) {
            for (RuinLocator.Cell c : RuinLocator.cells(centre.x, centre.z, 1, REACH)) {
                StructureStart start = generate(level, structure, new ChunkPos(c.chunkX(), c.chunkZ()));
                if (!start.isValid()) {
                    continue;
                }
                if (occupied(level, start.getBoundingBox())) {
                    occupied = true;
                    continue;
                }
                place(level, structure, start);
                return new Outcome(Optional.of(start.getBoundingBox().getCenter()), null);
            }
        }
        return new Outcome(Optional.empty(), occupied ? Refusal.OCCUPIED : Refusal.NO_SPOT);
    }

    /** Le biome ne compte pas : le staff choisit l'endroit. */
    private static StructureStart generate(ServerLevel level, Structure structure, ChunkPos chunk) {
        var source = level.getChunkSource();
        return structure.generate(level.registryAccess(), source.getGenerator(), source.getGenerator().getBiomeSource(),
                source.randomState(), level.getStructureManager(), level.getSeed(), chunk, 0, level, biome -> true);
    }

    /** Terre d'un joueur, zone du staff, ou autre Ruine : on n'écrase rien. */
    private static boolean occupied(ServerLevel level, BoundingBox box) {
        for (int x = SectionPos.blockToSectionCoord(box.minX()); x <= SectionPos.blockToSectionCoord(box.maxX()); x++) {
            for (int z = SectionPos.blockToSectionCoord(box.minZ()); z <= SectionPos.blockToSectionCoord(box.maxZ()); z++) {
                BlockPos at = new BlockPos((x << 4) + 8, box.getCenter().getY(), (z << 4) + 8);
                if (DomainIndex.at(level.dimension(), x, z) != null || ZoneService.hasFlag(level, at, ZoneFlag.NO_BUILD)
                        || level.getChunk(x, z).getAllReferences().entrySet().stream()
                        .anyMatch(e -> !e.getValue().isEmpty() && ruin(level, e.getKey()))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean ruin(ServerLevel level, Structure structure) {
        var id = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(structure);
        return id != null && id.getNamespace().equals(SkyzerBeyond.MOD_ID);
    }

    private static void place(ServerLevel level, Structure structure, StructureStart start) {
        BoundingBox box = start.getBoundingBox();
        ChunkPos origin = start.getChunkPos();
        level.getChunk(origin.x, origin.z).setStartForStructure(structure, start);
        ChunkPos.rangeClosed(new ChunkPos(SectionPos.blockToSectionCoord(box.minX()), SectionPos.blockToSectionCoord(box.minZ())),
                new ChunkPos(SectionPos.blockToSectionCoord(box.maxX()), SectionPos.blockToSectionCoord(box.maxZ()))).forEach(c -> {
            var chunk = level.getChunk(c.x, c.z);
            start.placeInChunk(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(),
                    new BoundingBox(c.getMinBlockX(), level.getMinBuildHeight(), c.getMinBlockZ(), c.getMaxBlockX(),
                            level.getMaxBuildHeight(), c.getMaxBlockZ()), c);
            chunk.addReferenceForStructure(structure, origin.toLong());
            chunk.setUnsaved(true);
        });
    }
}
