package fr.eriniumgroup.skyzer.warehouse.remote;

import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseConfig;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Terminal distant : posé n'importe où, sans rail ni câble. */
public final class RemoteBlock extends WarehouseBlock {

    public RemoteBlock(Properties p) {
        super(p);
    }

    @Override
    public boolean carriesData(BlockState state) {
        return false;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RemoteBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp && Guard.near(sp, level.dimension(), pos, 8.0) && WarehouseConfig.enabled()
                && level.getBlockEntity(pos) instanceof RemoteBlockEntity be) {
            if (WarehouseAccess.may(sp, be, WarehouseRight.SEE)) {
                RemoteHandlers.open(sp, be);
            } else {
                WarehouseAccess.refuse(sp, WarehouseRight.SEE);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        if (!keepsEntity(state, now) && level.getBlockEntity(pos) instanceof RemoteBlockEntity be) {
            be.dropAll(s -> Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), s));
        }
        super.onRemove(state, level, pos, now, moving);
    }
}
