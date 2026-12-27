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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Monte-charge : à empiler. Un robot y entre et en sort par n'importe quel côté, à n'importe quel étage ; un joueur y grimpe. */
public final class LiftBlock extends Block implements RailPiece {

    private static final VoxelShape POSTS = Shapes.or(box(0, 0, 0, 1, 16, 1), box(15, 0, 0, 16, 16, 1), box(0, 0, 15, 1, 16, 16), box(15, 0, 15, 16, 16, 16));

    /** Pied de la cage : une assise et des rails y sont dessinés. */
    public static final BooleanProperty FOOT = BooleanProperty.create("foot");

    public LiftBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FOOT, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FOOT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FOOT, !ctx.getLevel().getBlockState(ctx.getClickedPos().below()).is(this));
    }

    @Override
    public RailMap.Shape shape(BlockState state) {
        return RailMap.Shape.LIFT;
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(this) || canSupportRigidBlock(level, pos.below());
    }

    @Override
    public BlockState updateShape(BlockState state, Direction d, BlockState n, LevelAccessor level, BlockPos pos, BlockPos at) {
        return !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : d == Direction.DOWN ? state.setValue(FOOT, !n.is(this)) : state;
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
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return Shapes.block();
    }

    @Override
    public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return POSTS;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) {
        return true;
    }
}
