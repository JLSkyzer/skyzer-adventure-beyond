package fr.eriniumgroup.skyzer.vigie;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.protection.ProtectedBlock;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.net.DataNode;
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

/** Vigie : émet de la redstone selon le stock d'un Entrepôt, écran sur la face avant. Protégée (§9.6). */
public final class VigieBlock extends ProtectedBlock implements DataNode {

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
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        WarehouseService.changed(level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        if (!now.is(this) && level.getBlockEntity(pos) instanceof VigieBlockEntity be) {
            be.destroyed();
        }
        super.onRemove(state, level, pos, now, moving);
        WarehouseService.changed(level, pos);
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof VigieBlockEntity be ? be.signal() : 0;
    }

    /** Comme le reste de l'Entrepôt : le rang décide dans un Équipage, sinon le poseur et sa liste. */
    @Override
    public boolean canDismantle(ServerPlayer p, OwnedBlockEntity be) {
        return WarehouseAccess.may(p, be, WarehouseRight.MANAGE);
    }

    /** L'objet démonté ne garde que les réglages : pas le signal. */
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
        } else if (!WarehouseAccess.may(sp, be, WarehouseRight.MANAGE)) {
            sp.sendSystemMessage(Component.translatable("skyzer_beyond.vigie.not_owner"));
        } else {
            VigieHandlers.open(sp, be);
        }
        return InteractionResult.CONSUME;
    }
}
