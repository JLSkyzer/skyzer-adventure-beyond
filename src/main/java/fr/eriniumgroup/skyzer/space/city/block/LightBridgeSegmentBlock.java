package fr.eriniumgroup.skyzer.space.city.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Tablier d'un pont de lumière : sans collision éteint, plein et lumineux allumé. Incassable. */
public class LightBridgeSegmentBlock extends HalfTransparentBlock {

    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public LightBridgeSegmentBlock(Properties p) {
        super(p.strength(-1.0F, 3_600_000.0F).noLootTable().pushReaction(PushReaction.BLOCK).noOcclusion()
                .dynamicShape().lightLevel(s -> s.getValue(LIT) ? 10 : 0));
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(LIT);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(LIT) ? Shapes.block() : Shapes.empty();
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public boolean skipRendering(BlockState state, BlockState neighbour, Direction side) {
        return neighbour.is(this) && neighbour.getValue(LIT) == state.getValue(LIT);
    }
}
