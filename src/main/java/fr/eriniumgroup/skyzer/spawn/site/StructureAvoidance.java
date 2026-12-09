package fr.eriniumgroup.skyzer.spawn.site;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;

import java.util.List;

/** Les structures majeures que le spawn évite : ensembles du tag {@code #skyzer_beyond:spawn_avoid}. */
public final class StructureAvoidance {

    public static final TagKey<StructureSet> SPAWN_AVOID = TagKey.create(Registries.STRUCTURE_SET, SkyzerBeyond.id("spawn_avoid"));

    private StructureAvoidance() {}

    public static StructureProbe probe(ServerLevel level) {
        ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
        List<Holder<StructureSet>> sets = state.possibleStructureSets().stream().filter(h -> h.is(SPAWN_AVOID)).toList();
        return (cx, cz) -> {
            for (Holder<StructureSet> set : sets) {
                if (set.value().placement().isStructureChunk(state, cx, cz)) {
                    return true;
                }
            }
            return false;
        };
    }
}
