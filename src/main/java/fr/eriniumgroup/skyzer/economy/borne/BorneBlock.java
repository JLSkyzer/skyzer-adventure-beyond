package fr.eriniumgroup.skyzer.economy.borne;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.chronicles.objective.QuestEvent;
import fr.eriniumgroup.skyzer.chronicles.tracking.QuestEvents;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.EconomyConfig;
import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.protection.Ownership;
import fr.eriniumgroup.skyzer.protection.ProtectedBlock;
import fr.eriniumgroup.skyzer.web.WebNet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Borne du Réseau : dépôt, retrait et virement d'Éclats. Posée par les joueurs ; protégée comme les autres blocs du mod. */
public final class BorneBlock extends ProtectedBlock {

    public static final DirectionProperty FACING = net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    public static Block create() {
        return new BorneBlock(BlockBehaviour.Properties.of().noOcclusion().lightLevel(s -> 9));
    }

    private BorneBlock(BlockBehaviour.Properties p) {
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
    public boolean canDismantle(ServerPlayer p, OwnedBlockEntity be) {
        return be.owner() == null ? Guard.realPlayer(p) && Perms.isStaff(p) : Ownership.canManage(p, be);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BorneBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer sp) || !Guard.realPlayer(sp)) {
            return InteractionResult.FAIL;
        }
        if (!EconomyConfig.enabled()) {
            sp.displayClientMessage(Texts.tr("economy.error.disabled"), true);
            return InteractionResult.CONSUME;
        }
        WebNet.openMenu(sp, new SimpleMenuProvider((id, inv, pl) -> new BorneMenu(id, inv, pos), Component.translatable("block.skyzer_beyond.borne")),
                buf -> buf.writeBlockPos(pos), "borne", BorneState.of(sp, 0, null), pos);
        QuestEvents.fire(sp, QuestEvent.BORNE_USED);
        return InteractionResult.CONSUME;
    }
}
