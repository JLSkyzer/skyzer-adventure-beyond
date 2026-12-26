package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.MachineScope;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vazkii.botania.common.item.HornItem;

/** Botania : les cors ne fauchent rien chez le voisin. */
@Mixin(value = HornItem.class, remap = false)
public abstract class BotaniaHornMixin {

    @Inject(method = "canHarvest", at = @At("HEAD"), cancellable = true, remap = false)
    private static void skyzer$ownMeadow(Level level, ItemStack stack, BlockPos pos, LivingEntity user, @Coerce Object type, CallbackInfoReturnable<Boolean> cir) {
        if (user != null ? !TerrainGuard.allows(level, pos, Actor.of(user), DomainAction.BUILD) : !MachineScope.allows(level, pos, DomainAction.BUILD, "botania")) {
            cir.setReturnValue(false);
        }
    }
}
