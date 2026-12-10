package fr.eriniumgroup.skyzer.space.city.boss;

import fr.eriniumgroup.skyzer.protection.ProtectedBlock;
import fr.eriniumgroup.skyzer.space.city.CityContent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

/** Autel de la Rupture, au Palais : appelle l'Écho. */
public class RuptureAltarBlock extends ProtectedBlock {

    public RuptureAltarBlock(Properties p) {
        super(p.lightLevel(s -> 9).noOcclusion().noLootTable());
    }

    @Override
    protected boolean staffOnly() {
        return true;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RuptureAltarBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, CityContent.ALTAR_ENTITY.get(), RuptureAltarBlockEntity::serverTick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer p && hand == InteractionHand.MAIN_HAND
                && level.getBlockEntity(pos) instanceof RuptureAltarBlockEntity altar) {
            altar.summon(p);
        }
        return InteractionResult.CONSUME;
    }
}
