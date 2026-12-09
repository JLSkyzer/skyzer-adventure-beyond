package fr.eriniumgroup.skyzer.spawn.board;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.protection.ProtectedBlock;
import fr.eriniumgroup.skyzer.spawn.SpawnBlocks;
import fr.eriniumgroup.skyzer.spawn.SpawnConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Panthéon : mur de classements de 3 blocs de haut. Le maître (au centre) porte l'entité ; les blocs {@code part=true} de la même id
 * remplissent la largeur ({@code spawn.pantheonWidth}) et renvoient le clic au maître.
 */
public final class PantheonBlock extends ProtectedBlock {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty PART = BooleanProperty.create("part");
    public static final int HEIGHT = 3;

    public static Block create() {
        return new PantheonBlock(BlockBehaviour.Properties.of().noOcclusion().lightLevel(s -> 8));
    }

    private PantheonBlock(BlockBehaviour.Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, PART);
    }

    @Override
    protected boolean staffOnly() {
        return true;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = super.getStateForPlacement(ctx);
        return s == null ? null : s.setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return switch (s.getValue(FACING)) {
            case NORTH -> Block.box(0, 0, 12, 16, 16, 16);
            case SOUTH -> Block.box(0, 0, 0, 16, 16, 4);
            case WEST -> Block.box(12, 0, 0, 16, 16, 16);
            default -> Block.box(0, 0, 0, 4, 16, 16);
        };
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) ? null : new PantheonBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || state.getValue(PART) || type != SpawnBlocks.PANTHEON_BE.get()) {
            return null;
        }
        return (l, p, s, be) -> PantheonBlockEntity.serverTick(l, p, s, (PantheonBlockEntity) be);
    }

    @Override
    protected void onDismantle(ServerLevel l, BlockPos pos, OwnedBlockEntity be, ServerPlayer by) {
        clear(l, pos, l.getBlockState(pos).getValue(FACING));
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer sp) || !Guard.realPlayer(sp)) {
            return InteractionResult.FAIL;
        }
        BlockPos master = state.getValue(PART) ? findMaster(level, pos, state.getValue(FACING)) : pos;
        PantheonScreen.open(sp, master);
        return InteractionResult.CONSUME;
    }

    private static Direction along(Direction facing) {
        return facing.getClockWise();
    }

    private static BlockPos findMaster(Level level, BlockPos from, Direction facing) {
        Direction a = along(facing);
        int max = SpawnConfig.PANTHEON_WIDTH.get() / 2 + 1;
        for (int dy = 0; dy < HEIGHT; dy++) {
            for (int dx = -max; dx <= max; dx++) {
                BlockPos p = from.relative(a, dx).below(dy);
                BlockState s = level.getBlockState(p);
                if (s.getBlock() instanceof PantheonBlock && !s.getValue(PART)) {
                    return p;
                }
            }
        }
        return from;
    }

    /**
     * Bâtit le mur : le maître en {@code centre} (rangée du milieu), les parties autour sur {@code pantheonWidth} × 3 blocs.
     * Orientation : le mur de la place (20, 4, −27) regarde vers (0, 0) ; {@code facing} est calculée par le repère.
     */
    public static void build(ServerLevel level, BlockPos centre, Direction facing) {
        Block block = SpawnBlocks.PANTHEON.get();
        int half = SpawnConfig.PANTHEON_WIDTH.get() / 2;
        Direction a = along(facing);
        for (int dy = 0; dy < HEIGHT; dy++) {
            for (int dx = -half; dx <= half; dx++) {
                BlockPos p = centre.relative(a, dx).above(dy - 1);
                boolean master = dx == 0 && dy == 1;
                level.setBlock(p, block.defaultBlockState().setValue(FACING, facing).setValue(PART, !master), 3);
            }
        }
    }

    static void clear(ServerLevel level, BlockPos centre, Direction facing) {
        int half = SpawnConfig.PANTHEON_WIDTH.get() / 2;
        Direction a = along(facing);
        for (int dy = 0; dy < HEIGHT; dy++) {
            for (int dx = -half; dx <= half; dx++) {
                BlockPos p = centre.relative(a, dx).above(dy - 1);
                if (level.getBlockState(p).getBlock() instanceof PantheonBlock && !p.equals(centre)) {
                    level.removeBlock(p, false);
                }
            }
        }
    }
}
