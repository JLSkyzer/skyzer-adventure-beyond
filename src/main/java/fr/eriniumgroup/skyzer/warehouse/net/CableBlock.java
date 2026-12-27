package fr.eriniumgroup.skyzer.warehouse.net;

import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.pathfinder.PathComputationType;

/** Câble de données : fin, six directions. */
public final class CableBlock extends PipeBlock implements DataNode {

    public CableBlock(Properties p) {
        super(0.125F, p);
        BlockState s = stateDefinition.any();
        for (Direction d : Direction.values()) {
            s = s.setValue(PROPERTY_BY_DIRECTION.get(d), false);
        }
        registerDefaultState(s);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(NORTH, EAST, SOUTH, WEST, UP, DOWN);
    }

    public static boolean joins(BlockGetter level, BlockPos neighbour) {
        BlockState s = level.getBlockState(neighbour);
        return s.getBlock() instanceof DataNode n && n.carriesData(s);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = defaultBlockState();
        for (Direction d : Direction.values()) {
            s = s.setValue(PROPERTY_BY_DIRECTION.get(d), joins(ctx.getLevel(), ctx.getClickedPos().relative(d)));
        }
        return s;
    }

    /** Un rail se pose par-dessus : le câble reste sous lui. */
    @Override
    public boolean canBeReplaced(BlockState state, BlockPlaceContext ctx) {
        return ctx.getItemInHand().is(fr.eriniumgroup.skyzer.warehouse.WarehouseContent.RAIL_ITEM.get());
    }

    @Override
    public BlockState updateShape(BlockState state, Direction d, BlockState n, LevelAccessor level, BlockPos pos, BlockPos at) {
        return state.setValue(PROPERTY_BY_DIRECTION.get(d), joins(level, at));
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!old.is(this)) {
            WarehouseService.changed(level, pos);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        super.onRemove(state, level, pos, now, moving);
        if (!now.is(this)) {
            WarehouseService.changed(level, pos);
        }
    }

    @Override
    public boolean isPathfindable(BlockState s, BlockGetter l, BlockPos p, PathComputationType t) {
        return false;
    }
}
