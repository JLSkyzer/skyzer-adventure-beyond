package fr.eriniumgroup.skyzer.space.city.block;

import fr.eriniumgroup.skyzer.space.city.bridge.BridgeService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;

/** Borne d'ancrage d'un pont : toujours pleine ; clic droit avec de la Fusionite ou de la Sève pour l'allumer. */
public class LightBridgeAnchorBlock extends Block {

    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public LightBridgeAnchorBlock(Properties p) {
        super(p.strength(-1.0F, 3_600_000.0F).noLootTable().pushReaction(PushReaction.BLOCK)
                .lightLevel(s -> s.getValue(LIT) ? 12 : 3));
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(LIT);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer p && hand == InteractionHand.MAIN_HAND) {
            BridgeService.useAnchor(p, pos, p.getMainHandItem());
        }
        return InteractionResult.CONSUME;
    }
}
