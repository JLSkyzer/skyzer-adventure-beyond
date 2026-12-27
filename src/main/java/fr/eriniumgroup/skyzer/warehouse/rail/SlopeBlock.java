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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Rail en pente : monte d'un bloc vers là où regarde le joueur qui le pose. */
public final class SlopeBlock extends HorizontalDirectionalBlock implements RailPiece {

    private static final VoxelShape[] SHAPES = new VoxelShape[4];

    static {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            VoxelShape s = Shapes.empty();
            for (int i = 0; i < 4; i++) {
                int a = i * 4, h = i * 4 + 4;
                s = Shapes.or(s, switch (d) {
                    case SOUTH -> box(0, 0, a, 16, h, a + 4);
                    case NORTH -> box(0, 0, 12 - a, 16, h, 16 - a);
                    case EAST -> box(a, 0, 0, a + 4, h, 16);
                    default -> box(12 - a, 0, 0, 16 - a, h, 16);
                });
            }
            SHAPES[d.get2DDataValue()] = s;
        }
    }

    public SlopeBlock(Properties p) {
        super(p);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Override
    public RailMap.Shape shape(BlockState state) {
        return RailMap.Shape.slope(state.getValue(FACING).get2DDataValue());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return canSupportRigidBlock(level, pos.below());
    }

    @Override
    public BlockState updateShape(BlockState state, Direction d, BlockState n, LevelAccessor level, BlockPos pos, BlockPos at) {
        return state.canSurvive(level, pos) ? state : Blocks.AIR.defaultBlockState();
    }

    /** Le rail du haut n'est pas un voisin direct : on lui dit de se raccorder. */
    private static void tellTop(BlockState state, Level level, BlockPos pos) {
        WarehouseService.changed(level, pos);
        RailBlock.rejoin(level, pos.relative(state.getValue(FACING)).above());
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        tellTop(state, level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        super.onRemove(state, level, pos, now, moving);
        tellTop(state, level, pos);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPES[s.getValue(FACING).get2DDataValue()];
    }
}
