package fr.eriniumgroup.skyzer.world.block;

import fr.eriniumgroup.skyzer.world.SkyzerMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BuddingAmethystBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

/** Bloc bourgeonnant de Sève : fait pousser nos bourgeons comme l'améthyste, et ne lâche rien. */
public final class BuddingSapCrystalBlock extends BuddingAmethystBlock {

    public BuddingSapCrystalBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(GROWTH_CHANCE) != 0) {
            return;
        }
        Direction dir = Direction.values()[random.nextInt(Direction.values().length)];
        BlockPos at = pos.relative(dir);
        BlockState there = level.getBlockState(at);
        Block next = null;
        if (canClusterGrowAtState(there)) {
            next = SkyzerMaterials.SMALL_SAP_BUD.get();
        } else if (grownFrom(there, SkyzerMaterials.SMALL_SAP_BUD.get(), dir)) {
            next = SkyzerMaterials.MEDIUM_SAP_BUD.get();
        } else if (grownFrom(there, SkyzerMaterials.MEDIUM_SAP_BUD.get(), dir)) {
            next = SkyzerMaterials.LARGE_SAP_BUD.get();
        } else if (grownFrom(there, SkyzerMaterials.LARGE_SAP_BUD.get(), dir)) {
            next = SkyzerMaterials.SAP_CRYSTAL_CLUSTER.get();
        }
        if (next != null) {
            level.setBlockAndUpdate(at, next.defaultBlockState()
                    .setValue(AmethystClusterBlock.FACING, dir)
                    .setValue(AmethystClusterBlock.WATERLOGGED, there.getFluidState().getType() == Fluids.WATER));
        }
    }

    private static boolean grownFrom(BlockState state, Block bud, Direction dir) {
        return state.is(bud) && state.getValue(AmethystClusterBlock.FACING) == dir;
    }
}
