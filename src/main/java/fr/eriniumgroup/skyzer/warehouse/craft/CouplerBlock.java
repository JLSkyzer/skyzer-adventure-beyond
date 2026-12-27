package fr.eriniumgroup.skyzer.warehouse.craft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import org.jetbrains.annotations.Nullable;

/** Le Coupleur : ses griffes serrent la machine visée. */
public final class CouplerBlock extends WorkBlock {

    /** Côté de la machine. */
    public static final DirectionProperty TO = DirectionProperty.create("to");

    public CouplerBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(TO, Direction.SOUTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(TO);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction aimed = ctx.getClickedFace().getOpposite(), to = aimed;
        BlockEntity clicked = ctx.getLevel().getBlockEntity(ctx.getClickedPos().relative(aimed));
        // la sortie d'une grosse machine ne montre aucun inventaire : le bloc visé garde la priorité
        if (clicked == null || clicked instanceof fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity) {
            for (Direction d : Direction.values()) {
                if (machine(ctx.getLevel(), ctx.getClickedPos(), d)) {
                    to = d;
                    break;
                }
            }
        }
        return super.getStateForPlacement(ctx).setValue(TO, to);
    }

    private static boolean machine(Level level, BlockPos pos, Direction d) {
        BlockEntity be = level.isLoaded(pos.relative(d)) ? level.getBlockEntity(pos.relative(d)) : null;
        if (be == null || be instanceof fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity) {
            return false;
        }
        for (Direction f : Direction.values()) {
            if (be.getCapability(ForgeCapabilities.ITEM_HANDLER, f).isPresent()) {
                return true;
            }
        }
        return be.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent();
    }

    @Override
    protected void open(ServerPlayer p, WorkBlockEntity be) {
        CouplerHandlers.open(p, (CouplerBlockEntity) be);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CouplerBlockEntity(pos, state);
    }
}
