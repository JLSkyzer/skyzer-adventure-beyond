package fr.eriniumgroup.skyzer.space.city.quarter;

import fr.eriniumgroup.skyzer.protection.ProtectedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

/** Phare d'un quartier : le clic droit lance son défi. */
public class QuarterBeaconBlock extends ProtectedBlock {

    public static final EnumProperty<Quarter> QUARTER = EnumProperty.create("quarter", Quarter.class);

    public QuarterBeaconBlock(Properties p) {
        super(p.lightLevel(s -> 11).noOcclusion().noLootTable());
        registerDefaultState(stateDefinition.any().setValue(QUARTER, Quarter.MARKET));
    }

    @Override
    protected boolean staffOnly() {
        return true;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(QUARTER);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return null;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer p && hand == InteractionHand.MAIN_HAND) {
            Challenges.start(p, state.getValue(QUARTER), pos);
        }
        return InteractionResult.CONSUME;
    }
}
