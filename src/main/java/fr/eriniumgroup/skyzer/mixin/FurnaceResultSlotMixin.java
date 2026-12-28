package fr.eriniumgroup.skyzer.mixin;

import fr.eriniumgroup.skyzer.core.tracking.SmeltedCount;
import net.minecraft.world.inventory.FurnaceResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Retient ce qui quitte vraiment la case : elle remet son compteur à zéro avant de prévenir les mods. */
@Mixin(FurnaceResultSlot.class)
public abstract class FurnaceResultSlotMixin {

    @Shadow
    private int removeCount;

    @Inject(method = "checkTakeAchievements", at = @At("HEAD"))
    private void skyzer$begin(ItemStack stack, CallbackInfo ci) {
        SmeltedCount.begin(this.removeCount);
    }

    @Inject(method = "checkTakeAchievements", at = @At("RETURN"))
    private void skyzer$end(ItemStack stack, CallbackInfo ci) {
        SmeltedCount.end();
    }
}
