package fr.eriniumgroup.skyzer.warehouse.screen;

import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseConfig;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Écran mural (S7.1) : des plaques contre un mur, qui n'en font qu'une dès qu'elles forment un rectangle, jusqu'à 5 × 3. */
public final class ScreenBlock extends WarehouseBlock {

    private static final VoxelShape NORTH = box(0, 0, 13, 16, 16, 16), SOUTH = box(0, 0, 0, 16, 16, 3), WEST = box(13, 0, 0, 16, 16, 16), EAST = box(0, 0, 0, 3, 16, 16);

    public ScreenBlock(Properties p) {
        super(p);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ScreenBlockEntity(pos, state);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        // contre un autre écran, on continue sur le même mur
        BlockState next = ctx.getLevel().getBlockState(ctx.getClickedPos().relative(ctx.getClickedFace().getOpposite()));
        Direction face = ctx.getClickedFace();
        return defaultBlockState().setValue(FACING, next.is(this) && next.getValue(FACING).getAxis() != face.getAxis() ? next.getValue(FACING)
                : face.getAxis().isHorizontal() ? face : ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return switch (s.getValue(FACING)) {
            case NORTH -> NORTH;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            default -> EAST;
        };
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!level.isClientSide) {
            if (old.is(this) && old.getValue(FACING) != state.getValue(FACING)) {
                ScreenBlockEntity.regroup(level, pos, old.getValue(FACING));
            }
            ScreenBlockEntity.regroup(level, pos, state.getValue(FACING));
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        super.onRemove(state, level, pos, now, moving);
        if (!level.isClientSide && !now.is(this)) {
            ScreenBlockEntity.regroup(level, pos, state.getValue(FACING));
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (hit.getDirection() != state.getValue(FACING) || held.getItem() instanceof BlockItem b && b.getBlock() == this) {
            return InteractionResult.PASS; // on est en train de l'agrandir
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp && Guard.near(sp, level.dimension(), pos, 8.0) && WarehouseConfig.enabled()
                && level.getBlockEntity(pos) instanceof ScreenBlockEntity be) {
            ScreenBlockEntity whole = be.whole();
            if (whole == null || !WarehouseAccess.may(sp, whole, WarehouseRight.MANAGE)) {
                WarehouseAccess.refuse(sp, WarehouseRight.MANAGE);
            } else {
                set(sp, whole, held);
                WallScreens.show(sp.server, whole);
            }
        }
        return InteractionResult.CONSUME;
    }

    /** Main vide : ce qu'il montre, ou l'étage si on est accroupi. Un objet : on l'épingle, ou on le retire. */
    private static void set(ServerPlayer p, ScreenBlockEntity s, ItemStack held) {
        if (!held.isEmpty() && s.mode() == ScreenBlockEntity.Mode.STOCK) {
            boolean on = s.pin(ItemKey.of(held));
            p.displayClientMessage(Texts.tr(on ? "warehouse.screen.pinned" : "warehouse.screen.unpinned", held.getHoverName()), true);
        } else if (p.isSecondaryUseActive() && s.mode() == ScreenBlockEntity.Mode.PLAN) {
            s.nextFloor();
        } else {
            s.next();
            p.displayClientMessage(Texts.tr("warehouse.screen." + s.mode().id()), true);
        }
    }

    @Nullable
    @Override
    public BlockState rotate(BlockState s, net.minecraft.world.level.block.Rotation r) {
        return s.setValue(FACING, r.rotate(s.getValue(FACING)));
    }
}
