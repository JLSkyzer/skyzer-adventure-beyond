package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vazkii.botania.common.item.rod.ShiftingCrustRodItem;

/** Botania : le bâton de permutation ne change pas les blocs du voisin. */
@Mixin(value = ShiftingCrustRodItem.class, remap = false)
public abstract class BotaniaCrustMixin {

    @Inject(method = "exchange", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$ownBlocks(Level level, Player player, BlockPos pos, ItemStack rod, Item replacement, CallbackInfoReturnable<Integer> cir) {
        if (!TerrainGuard.allows(level, pos, Actor.of(player), DomainAction.BUILD)) {
            cir.setReturnValue(0);
        }
    }
}
