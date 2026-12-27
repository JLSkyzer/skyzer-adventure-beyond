package fr.eriniumgroup.skyzer.warehouse.rail;

import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.WarehouseSounds;
import fr.eriniumgroup.skyzer.warehouse.net.DataNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Porte automatique, haute de deux blocs, posée sur la voie : ses battants coulissent devant un robot et se referment derrière
 * lui. Comme tout bloc de l'Entrepôt, elle laisse passer les données : un mur percé d'une porte ne coupe pas le câble. Un joueur l'ouvre d'un clic, s'il a droit à cet Entrepôt.
 */
public final class PorterDoorBlock extends HorizontalDirectionalBlock implements DataNode, RailPiece {

    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    /** Ouverture : 0 fermée, 3 grande ouverte. */
    public static final IntegerProperty SLIDE = IntegerProperty.create("slide", 0, 3);
    public static final int OPEN = 3;

    private static final VoxelShape[][] SHAPES = new VoxelShape[2][4];

    static {
        for (int s = 0; s <= OPEN; s++) {
            double leaf = s == OPEN ? 1.5 : 8 - s * 2;
            SHAPES[0][s] = Shapes.or(box(0, 0, 6, leaf, 16, 10), box(16 - leaf, 0, 6, 16, 16, 10));
            SHAPES[1][s] = Shapes.or(box(6, 0, 0, 10, 16, leaf), box(6, 0, 16 - leaf, 10, 16, 16));
        }
    }

    public PorterDoorBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER).setValue(SLIDE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, HALF, SLIDE);
    }

    @Nullable
    @Override
    public RailMap.Shape shape(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? RailMap.Shape.door(state.getValue(FACING).get2DDataValue() % 2) : null;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos up = ctx.getClickedPos().above();
        return ctx.getLevel().isOutsideBuildHeight(up) || !ctx.getLevel().getBlockState(up).canBeReplaced(ctx) ? null
                : defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? level.getBlockState(pos.below()).is(this) : canSupportRigidBlock(level, pos.below());
    }

    @Override
    public BlockState updateShape(BlockState state, Direction d, BlockState n, LevelAccessor level, BlockPos pos, BlockPos at) {
        boolean lower = state.getValue(HALF) == DoubleBlockHalf.LOWER;
        boolean cut = d == (lower ? Direction.UP : Direction.DOWN) && (!n.is(this) || n.getValue(HALF) == state.getValue(HALF));
        return cut || !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    /**
     * Fait coulisser les battants d'un cran, sans jamais se refermer sur quelqu'un.
     *
     * @return vrai s'il reste du chemin à faire
     */
    public static boolean slide(ServerLevel level, BlockPos pos, boolean open) {
        BlockState s = level.getBlockState(pos), up = level.getBlockState(pos.above());
        if (!(s.getBlock() instanceof PorterDoorBlock) || !up.is(s.getBlock()) || s.getValue(SLIDE) == (open ? OPEN : 0)) {
            return false;
        }
        int at = s.getValue(SLIDE);
        if (!open && !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos.offset(1, 2, 1))).isEmpty()) {
            return true;
        }
        if (at == (open ? 0 : OPEN)) {
            level.playSound(null, pos, WarehouseSounds.DOOR.get(), SoundSource.BLOCKS, 1F, open ? 1F : 0.9F);
        }
        int next = at + (open ? 1 : -1);
        level.setBlock(pos, s.setValue(SLIDE, next), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.setBlock(pos.above(), up.setValue(SLIDE, next), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        return next != (open ? OPEN : 0);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            WarehouseService.get(sp.server).openDoor(sp, state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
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
    public PushReaction getPistonPushReaction(BlockState s) {
        return PushReaction.BLOCK;
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPES[s.getValue(FACING).get2DDataValue() % 2][s.getValue(SLIDE)];
    }
}
