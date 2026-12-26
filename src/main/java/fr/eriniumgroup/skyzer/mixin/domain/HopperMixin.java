package fr.eriniumgroup.skyzer.mixin.domain;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.Hopper;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Domaines : un entonnoir ne pousse rien chez le voisin, un wagon étranger ne vide pas les coffres au-dessus de lui. */
@Mixin(value = HopperBlockEntity.class, priority = 500)
public abstract class HopperMixin {

    // paramètres changés par Forge : absente de la table de remappage, même nom en dev et en production
    @Inject(method = "ejectItems(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/HopperBlockEntity;)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private static void skyzer$noGift(Level level, BlockPos pos, BlockState state, HopperBlockEntity hopper, CallbackInfoReturnable<Boolean> cir) {
        if (TerrainGuard.crosses(level, pos, pos.relative(state.getValue(HopperBlock.FACING)))) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "suckInItems", at = @At("HEAD"), cancellable = true)
    private static void skyzer$noTheft(Level level, Hopper hopper, CallbackInfoReturnable<Boolean> cir) {
        // une Parcelle s'arrête parfois juste au-dessus d'un entonnoir du bailleur
        if (hopper instanceof BlockEntity block && TerrainGuard.crosses(level, block.getBlockPos(), block.getBlockPos().above())
                || hopper instanceof Entity cart && !TerrainGuard.allows(level, cart.blockPosition().above(), Actor.of(cart), DomainAction.CONTAINER)) {
            cir.setReturnValue(false);
        }
    }
}
