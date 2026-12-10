package fr.eriniumgroup.skyzer.space.city.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Végétation cristallisée : tient sur tout dessus plein (pierre skyzéenne, givre, neige). */
public class CrystalFloraBlock extends BushBlock {

    private static final VoxelShape SHAPE = box(2, 0, 2, 14, 13, 14);

    public CrystalFloraBlock(Properties p) {
        super(p);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.isFaceSturdy(level, pos, net.minecraft.core.Direction.UP);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
