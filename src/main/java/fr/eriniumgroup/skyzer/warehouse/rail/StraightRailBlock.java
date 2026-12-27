package fr.eriniumgroup.skyzer.warehouse.rail;

import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Rail droit qui règle la circulation : sens unique, ou feu qu'un signal de redstone passe au rouge. */
public final class StraightRailBlock extends HorizontalDirectionalBlock implements RailPiece {

    public static final BooleanProperty RED = BlockStateProperties.POWERED;
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 3, 16);

    private final boolean signal;

    public StraightRailBlock(boolean signal, Properties p) {
        super(p);
        this.signal = signal;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(RED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, RED);
    }

    @Override
    public RailMap.Shape shape(BlockState state) {
        int d = state.getValue(FACING).get2DDataValue();
        return signal ? RailMap.Shape.signal(d % 2, state.getValue(RED)) : RailMap.Shape.oneWay(d);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection()).setValue(RED, signal && ctx.getLevel().hasNeighborSignal(ctx.getClickedPos()));
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return canSupportRigidBlock(level, pos.below());
    }

    @Override
    public BlockState updateShape(BlockState state, Direction d, BlockState n, LevelAccessor level, BlockPos pos, BlockPos at) {
        return state.canSurvive(level, pos) ? state : Blocks.AIR.defaultBlockState();
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, BlockPos at, boolean moving) {
        if (signal && !level.isClientSide && state.getValue(RED) != level.hasNeighborSignal(pos)) {
            level.setBlock(pos, state.cycle(RED), Block.UPDATE_ALL);
        }
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (old.is(this) && old.getValue(FACING) == state.getValue(FACING)) {
            WarehouseService.signalled(level, pos, state.getValue(RED));
            return;
        }
        WarehouseService.changed(level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        super.onRemove(state, level, pos, now, moving);
        if (!now.is(this)) {
            WarehouseService.changed(level, pos);
        }
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }
}
