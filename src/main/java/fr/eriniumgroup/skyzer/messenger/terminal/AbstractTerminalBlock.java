package fr.eriniumgroup.skyzer.messenger.terminal;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.messenger.MessengerConfig;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.protection.ProtectedBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Terminal de Messager : bloc protégé (incassable, explosions et machines sans effet, démontage par le propriétaire ou le
 * staff). Le propriétaire est le poseur, sauf objet « public » donné par {@code /skz terminal public}. Modèle provisoire.
 */
public abstract class AbstractTerminalBlock extends ProtectedBlock {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    protected AbstractTerminalBlock(BlockBehaviour.Properties p) {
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

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof AbstractTerminalBlockEntity t) {
            if (!t.publicFlag()) {
                super.setPlacedBy(level, pos, state, placer, stack);
            }
            t.refreshRegistration();
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (level instanceof ServerLevel sl && !state.is(newState.getBlock())
                && level.getBlockEntity(pos) instanceof AbstractTerminalBlockEntity t) {
            // Démonté ou détruit : les files restent, un terminal reposé avec le même identifiant les reprend.
            MessengerService.get(sl.getServer()).markTerminalRemoved(t.terminalId());
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    /** Démontage : le tampon est rendu au joueur (ce qui ne tient pas tombe à ses pieds), jamais emporté dans l'objet. */
    @Override
    protected void onDismantle(ServerLevel l, BlockPos pos, OwnedBlockEntity be, ServerPlayer by) {
        for (ItemStack st : takeContents(be)) {
            if (!by.getInventory().add(st)) {
                by.drop(st, false);
            }
        }
    }

    @Override
    protected List<ItemStack> takeContents(OwnedBlockEntity be) {
        List<ItemStack> out = new ArrayList<>();
        if (be instanceof AbstractTerminalBlockEntity t) {
            for (ItemStackHandler h : List.of(t.buffer(), t.upgrades())) {
                for (int i = 0; i < h.getSlots(); i++) {
                    if (!h.getStackInSlot(i).isEmpty()) {
                        out.add(h.getStackInSlot(i));
                        h.setStackInSlot(i, ItemStack.EMPTY);
                    }
                }
            }
        }
        return out;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer sp) || !Guard.realPlayer(sp) || !Guard.near(sp, level.dimension(), pos, 8.0)) {
            return InteractionResult.FAIL;
        }
        if (!MessengerConfig.enabled() || !(level.getBlockEntity(pos) instanceof AbstractTerminalBlockEntity be)) {
            return InteractionResult.CONSUME;
        }
        TerminalHandlers.open(sp, pos, be);
        return InteractionResult.CONSUME;
    }
}
