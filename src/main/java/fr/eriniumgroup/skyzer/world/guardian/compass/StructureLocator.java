package fr.eriniumgroup.skyzer.world.guardian.compass;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;

import javax.annotation.Nullable;

/** Recherche d'une structure par tag ; remplaçable par les essais. */
@FunctionalInterface
public interface StructureLocator {

    @Nullable
    BlockPos find(ServerLevel level, TagKey<Structure> tag, BlockPos from, int radiusChunks);
}
