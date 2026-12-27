package fr.eriniumgroup.skyzer.warehouse.net;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Câble caché derrière une façade (S5.2) : il a l'aspect du bloc plein posé dessus, et laisse passer les données. Casser
 * rend le câble et le bloc ; Maj + clic droit, main vide, ne retire que la façade.
 */
public final class FacadeBlock extends BaseEntityBlock implements DataNode {

    public FacadeBlock(Properties p) {
        super(p);
    }

    /** L'aspect que prendrait la façade, ou {@code null} si cet objet n'est pas un bloc plein ordinaire. */
    @Nullable
    private static BlockState look(Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (!(held.getItem() instanceof BlockItem item) || held.hasTag() || item.getBlock().asItem() != item) {
            return null;
        }
        BlockState s = item.getBlock().getStateForPlacement(new BlockPlaceContext(new UseOnContext(player, hand, hit)));
        return s != null && !s.hasBlockEntity() && s.getRenderShape() == RenderShape.MODEL && !(s.getBlock() instanceof DataNode)
                && s.isSolidRender(level, pos) && Block.isShapeFullBlock(s.getCollisionShape(level, pos)) ? s : null;
    }

    /** Clic droit d'un bloc plein sur un câble nu. */
    static InteractionResult cover(Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BlockState look = player.mayBuild() ? look(level, pos, player, hand, hit) : null;
        if (look == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            if (!TerrainGuard.check(level, pos, player, DomainAction.BUILD)) {
                return InteractionResult.FAIL;
            }
            level.setBlock(pos, WarehouseContent.FACADE.get().defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof FacadeBlockEntity be) {
                be.setLook(look);
            }
            level.playSound(null, pos, look.getSoundType(level, pos, player).getPlaceSound(), SoundSource.BLOCKS, 1F, 0.9F);
            if (!player.getAbilities().instabuild) {
                player.getItemInHand(hand).shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty() || !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            if (!TerrainGuard.check(level, pos, player, DomainAction.BUILD) || !(level.getBlockEntity(pos) instanceof FacadeBlockEntity be)) {
                return InteractionResult.FAIL;
            }
            ItemStack back = be.item();
            level.playSound(null, pos, getSoundType(state, level, pos, player).getBreakSound(), SoundSource.BLOCKS, 1F, 1F);
            level.setBlock(pos, Block.updateFromNeighbourShapes(WarehouseContent.CABLE.get().defaultBlockState(), level, pos), Block.UPDATE_ALL);
            if (!player.getAbilities().instabuild && !back.isEmpty() && !player.addItem(back)) {
                player.drop(back, false);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FacadeBlockEntity(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> out = new ArrayList<>(List.of(new ItemStack(WarehouseContent.CABLE_ITEM.get())));
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof FacadeBlockEntity be && !be.item().isEmpty()) {
            out.add(be.item());
        }
        return out;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
        return level.getBlockEntity(pos) instanceof FacadeBlockEntity be && !be.item().isEmpty() ? be.item() : new ItemStack(WarehouseContent.CABLE_ITEM.get());
    }

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return level.getBlockEntity(pos) instanceof FacadeBlockEntity be && be.look() != null ? be.look().getSoundType(level, pos, entity) : super.getSoundType(state, level, pos, entity);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!old.is(this)) {
            WarehouseService.changed(level, pos);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        super.onRemove(state, level, pos, now, moving);
        if (!now.is(this)) {
            WarehouseService.changed(level, pos);
        }
    }
}
