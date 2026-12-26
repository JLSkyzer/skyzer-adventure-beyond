package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Immersive Engineering : l'excavatrice s'arrête à la frontière. */
@Pseudo
@Mixin(targets = "blusunrize.immersiveengineering.common.blocks.multiblocks.logic.ExcavatorLogic", remap = false)
public abstract class ExcavatorMixin {

    @Inject(method = "digBlock", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$ownRock(BlockPos pos, @Coerce Object site, CallbackInfoReturnable<ItemStack> cir) {
        if (!ModBridge.multiblock(site, pos)) {
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }
}
