package fr.eriniumgroup.skyzer.warehouse.port;

import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseConfig;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import org.jetbrains.annotations.Nullable;

/** Importeur et Exporteur (S7.4) : collé à un inventaire, il le vide ou le remplit ; le Porteur fait le reste. */
public final class PortBlock extends WarehouseBlock {

    /** Côté de l'inventaire collé. */
    public static final DirectionProperty TO = DirectionProperty.create("to");

    private final boolean exporter;

    public PortBlock(boolean exporter, Properties p) {
        super(p);
        this.exporter = exporter;
        registerDefaultState(defaultBlockState().setValue(TO, Direction.SOUTH));
    }

    public boolean exporter() {
        return exporter;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(TO);
    }

    /** Vers le bloc visé ; s'il n'a pas d'inventaire, vers le premier voisin qui en a un. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction aimed = ctx.getClickedFace().getOpposite(), to = aimed;
        if (!inventory(ctx.getLevel(), ctx.getClickedPos(), aimed)) {
            for (Direction d : Direction.values()) {
                if (inventory(ctx.getLevel(), ctx.getClickedPos(), d)) {
                    to = d;
                    break;
                }
            }
        }
        return super.getStateForPlacement(ctx).setValue(TO, to);
    }

    private static boolean inventory(Level level, BlockPos pos, Direction d) {
        BlockEntity be = level.isLoaded(pos.relative(d)) ? level.getBlockEntity(pos.relative(d)) : null;
        return be != null && be.getCapability(ForgeCapabilities.ITEM_HANDLER, d.getOpposite()).isPresent();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PortBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp && Guard.near(sp, level.dimension(), pos, 8.0) && WarehouseConfig.enabled()
                && level.getBlockEntity(pos) instanceof PortBlockEntity be) {
            if (WarehouseAccess.may(sp, be, WarehouseRight.MANAGE)) {
                PortHandlers.open(sp, be);
            } else {
                WarehouseAccess.refuse(sp, WarehouseRight.MANAGE);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        if (!keepsEntity(state, now) && level.getBlockEntity(pos) instanceof PortBlockEntity be) {
            be.dropAll(s -> Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), s));
        }
        super.onRemove(state, level, pos, now, moving);
    }
}
