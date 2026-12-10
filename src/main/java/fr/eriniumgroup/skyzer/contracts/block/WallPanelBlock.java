package fr.eriniumgroup.skyzer.contracts.block;

import fr.eriniumgroup.skyzer.contracts.ContractsConfig;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.protection.ProtectedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Panneau mural réservé au staff qui ouvre un écran. */
public abstract class WallPanelBlock extends ProtectedBlock {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    protected WallPanelBlock(BlockBehaviour.Properties p) {
        super(p);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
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

    /** Épaisseur du panneau, en seizièmes, et marge sur les bords. */
    protected abstract int margin();

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        int a = margin();
        int b = 16 - a;
        return switch (s.getValue(FACING)) {
            case NORTH -> Block.box(a, a, 13, b, b, 16);
            case SOUTH -> Block.box(a, a, 0, b, b, 3);
            case WEST -> Block.box(13, a, a, 16, b, b);
            default -> Block.box(0, a, a, 3, b, b);
        };
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ContractBlockEntity(pos, state);
    }

    protected abstract void open(ServerPlayer player, BlockPos pos);

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer sp) || !Guard.realPlayer(sp)) {
            return InteractionResult.FAIL;
        }
        if (!ContractsConfig.enabled()) {
            sp.sendSystemMessage(Texts.tr("contracts.disabled"));
            return InteractionResult.CONSUME;
        }
        open(sp, pos);
        return InteractionResult.CONSUME;
    }

    protected static Direction defaultFacing() {
        return Direction.NORTH;
    }
}
