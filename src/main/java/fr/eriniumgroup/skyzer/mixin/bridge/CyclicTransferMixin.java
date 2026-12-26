package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cyclic : les blocs sans fil ne livrent ni ne prennent rien chez le voisin. */
@Pseudo
@Mixin(targets = "com.lothrazar.cyclic.block.TileBlockEntityCyclic", remap = false)
public abstract class CyclicTransferMixin {

    @Inject(method = "moveItemsDimensional", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$items(@Coerce Object target, int max, @Coerce Object handler, int slot, CallbackInfoReturnable<Boolean> cir) {
        if (!ModBridge.cyclicTarget((BlockEntity) (Object) this, target)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "moveFluidsDimensional", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$fluids(@Coerce Object target, int max, @Coerce Object handler, CallbackInfo ci) {
        if (!ModBridge.cyclicTarget((BlockEntity) (Object) this, target)) {
            ci.cancel();
        }
    }

    @Inject(method = "moveItems(Lnet/minecraft/core/Direction;Lnet/minecraft/core/BlockPos;ILnet/minecraftforge/items/IItemHandler;I)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$neighbour(Direction side, BlockPos target, int max, @Coerce Object handler, int slot, CallbackInfoReturnable<Boolean> cir) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (!TerrainGuard.machine(self.getLevel(), self.getBlockPos(), target, DomainAction.CONTAINER, "cyclic")) {
            cir.setReturnValue(false);
        }
    }
}
