package fr.eriniumgroup.skyzer.spawn;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Avenues du spawn : quatre bandes de 7 blocs de la sortie de l'emprise au bord de la couronne, en chemin de terre. */
public final class SpawnAvenues {

    private SpawnAvenues() {}

    public static void apply(ServerLevel level, BlockPos anchor, int half, int ring) {
        for (int d = half + 1; d <= half + ring; d++) {
            for (int w = -3; w <= 3; w++) {
                path(level, anchor.getX() + d, anchor.getZ() + w);
                path(level, anchor.getX() - d, anchor.getZ() + w);
                path(level, anchor.getX() + w, anchor.getZ() + d);
                path(level, anchor.getX() + w, anchor.getZ() - d);
            }
        }
    }

    private static void path(ServerLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        BlockPos pos = new BlockPos(x, y, z);
        BlockState s = level.getBlockState(pos);
        if (s.isAir() || !s.getFluidState().isEmpty() || !s.blocksMotion()) {
            return;
        }
        BlockPos above = pos.above();
        if (!level.getBlockState(above).isAir()) {
            level.setBlock(above, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.setBlock(pos, Blocks.DIRT_PATH.defaultBlockState(), Block.UPDATE_CLIENTS);
    }
}
