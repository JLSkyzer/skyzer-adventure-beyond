package fr.eriniumgroup.skyzer.vigie;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.protection.Ownership;
import fr.eriniumgroup.skyzer.protection.ProtectedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Vigie : émet de la redstone selon le stock d'un réseau AE2, écran sur la face avant. Protégée (§9.6). */
public final class VigieBlock extends ProtectedBlock {

    /** Face qui porte l'écran, tournée vers le joueur à la pose. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public static Block create() {
        return new VigieBlock(BlockBehaviour.Properties.of().noOcclusion());
    }

    private VigieBlock(BlockBehaviour.Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = super.getStateForPlacement(ctx);
        return s == null ? null : s.setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VigieBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, VigieContent.STOCK_WATCHER_BE.get(), VigieBlockEntity::serverTick);
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof VigieBlockEntity be ? be.signal() : 0;
    }

    /** L'objet démonté ne garde que les réglages : ni nœud de grille ni signal. */
    @Override
    protected ItemStack dismantleDrop(ServerLevel level, BlockPos pos, BlockState state, OwnedBlockEntity be) {
        ItemStack stack = new ItemStack(this);
        if (be instanceof VigieBlockEntity vigie) {
            BlockItem.setBlockEntityData(stack, be.getType(), vigie.settingsTag());
        }
        return stack;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer sp) || !Guard.realPlayer(sp)
                || !(level.getBlockEntity(pos) instanceof VigieBlockEntity be)) {
            return InteractionResult.FAIL;
        }
        if (!VigieConfig.enabled()) {
            sp.sendSystemMessage(Component.translatable("skyzer_beyond.vigie.disabled"));
        } else if (!Ownership.canManage(sp, be)) {
            sp.sendSystemMessage(Component.translatable("skyzer_beyond.vigie.not_owner"));
        } else {
            if (be.stockSource().foreign()) {
                sp.sendSystemMessage(Component.translatable("skyzer_beyond.vigie.foreign_network"));
            }
            VigieHandlers.open(sp, be);
        }
        return InteractionResult.CONSUME;
    }
}
