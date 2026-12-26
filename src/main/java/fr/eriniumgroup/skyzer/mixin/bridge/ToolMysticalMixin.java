package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mystical Agriculture : labour et chemins en zone, case par case. */
@Pseudo
@Mixin(targets = {
        "com.blakebr0.mysticalagriculture.augment.PathingAOEAugment",
        "com.blakebr0.mysticalagriculture.augment.TillingAOEAugment"}, remap = false)
public abstract class ToolMysticalMixin {

    @Inject(method = {"tryTill", "tryPath"}, at = @At("HEAD"), cancellable = true, remap = false)
    private static void skyzer$ownField(ItemStack stack, Player player, Level level, BlockPos pos, Direction side, @Coerce Object hand, CallbackInfoReturnable<Boolean> cir) {
        if (!TerrainGuard.allows(level, pos, Actor.of(player), DomainAction.BUILD)) {
            cir.setReturnValue(false);
        }
    }
}
