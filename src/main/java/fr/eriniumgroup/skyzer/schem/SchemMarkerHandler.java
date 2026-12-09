package fr.eriniumgroup.skyzer.schem;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;

/** Action d'un marqueur {@code SkyzerMarqueurs} : la même poignée sert à la pose précise et à la génération du monde. */
@FunctionalInterface
public interface SchemMarkerHandler {
    void apply(WorldGenLevel level, BlockPos worldPos, Rotation rotation, CompoundTag data, RandomSource random);
}
