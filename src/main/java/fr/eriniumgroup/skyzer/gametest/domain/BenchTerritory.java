package fr.eriniumgroup.skyzer.gametest.domain;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Une façon de protéger 3 × 3 chunks : la nôtre, ou celle de FTB Chunks. */
public interface BenchTerritory {

    String name();

    /** Protège au nom de {@code owner} les 3 × 3 chunks autour de {@code center} ; lève une exception sinon. */
    void protect(ServerPlayer owner, ServerLevel level, BlockPos center);

    void release(ServerPlayer owner, ServerLevel level, BlockPos center);
}
