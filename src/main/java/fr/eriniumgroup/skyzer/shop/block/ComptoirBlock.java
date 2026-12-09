package fr.eriniumgroup.skyzer.shop.block;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.protection.ProtectedBlock;
import fr.eriniumgroup.skyzer.shop.ShopConfig;
import fr.eriniumgroup.skyzer.shop.ShopPermissions;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.web.ShopEditorHandlers;
import fr.eriniumgroup.skyzer.web.WebNet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import org.jetbrains.annotations.Nullable;

/**
 * Comptoir skyzéen (admin shop) : pose et démontage réservés au staff, incassable pour tous les autres (dureté -1,
 * résistance énorme, filtre d'explosion de {@link ProtectedBlock}). Plusieurs Comptoirs partagent le même catalogue ; leurs
 * positions sont tenues par {@link ShopService}. Modèle et texture provisoires (voir {@code docs/superpowers/plans},
 * tâche 3 du jalon M4, en attente de la validation de Killian).
 */
public final class ComptoirBlock extends ProtectedBlock {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 14, 16);

    public static Block create() {
        return new ComptoirBlock(BlockBehaviour.Properties.of().noOcclusion().lightLevel(s -> 8));
    }

    private ComptoirBlock(BlockBehaviour.Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    /** Pose et démontage réservés au staff (point d'extension de {@link ProtectedBlock}). */
    @Override
    protected boolean staffOnly() {
        return true;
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

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ComptoirBlockEntity(pos, state);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (level instanceof ServerLevel sl && !old.is(this)) {
            ShopService.get(sl.getServer()).registerComptoir(GlobalPos.of(sl.dimension(), pos));
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (level instanceof ServerLevel sl && !state.is(newState.getBlock())) {
            ShopService.get(sl.getServer()).unregisterComptoir(GlobalPos.of(sl.dimension(), pos));
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer sp) || !Guard.realPlayer(sp) || !Guard.near(sp, level.dimension(), pos, 8.0)) {
            return InteractionResult.FAIL;
        }
        if (!ShopConfig.enabled()) {
            return InteractionResult.CONSUME;
        }
        if (sp.isShiftKeyDown() && ShopPermissions.canEdit(sp)) {
            ShopEditorHandlers.open(sp, pos);
            return InteractionResult.CONSUME;
        }
        // Remplacé par ComptoirHandlers.open (tâche 6) : état complet de la page à l'ouverture.
        WebNet.open(sp, "comptoir", new JsonObject(), pos);
        return InteractionResult.CONSUME;
    }
}
