package fr.eriniumgroup.skyzer.warehouse.craft;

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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Station d'automatisation : on y écrit et on y range les cartes de recette. Un clic avec des cartes en main les y met. */
public final class AutomationBlock extends WarehouseBlock {

    public AutomationBlock(Properties p) {
        super(p);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AutomationBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer sp) || !Guard.near(sp, level.dimension(), pos, 8.0) || !WarehouseConfig.enabled()
                || !(level.getBlockEntity(pos) instanceof AutomationBlockEntity be)) {
            return InteractionResult.CONSUME;
        }
        if (!WarehouseAccess.may(sp, be, WarehouseRight.MANAGE)) {
            WarehouseAccess.refuse(sp, WarehouseRight.MANAGE);
            return InteractionResult.CONSUME;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof RecipeCardItem) {
            int n = be.insert(held);
            if (n > 0) {
                if (!player.getAbilities().instabuild) {
                    held.shrink(n);
                }
                level.playSound(null, pos, net.minecraft.sounds.SoundEvents.BOOK_PUT, net.minecraft.sounds.SoundSource.BLOCKS, 1F, 1.2F);
            } else {
                WarehouseAccess.refuse(sp, "warehouse.card.full");
            }
            return InteractionResult.CONSUME;
        }
        CraftHandlers.openAutomation(sp, be);
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        if (!keepsEntity(state, now) && level.getBlockEntity(pos) instanceof AutomationBlockEntity be) {
            be.dropAll(s -> Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), s));
        }
        super.onRemove(state, level, pos, now, moving);
    }
}
