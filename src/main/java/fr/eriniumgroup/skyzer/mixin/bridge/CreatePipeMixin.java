package fr.eriniumgroup.skyzer.mixin.bridge;

import com.simibubi.create.content.fluids.OpenEndedPipe;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Create : un tuyau ouvert ne verse ni n'aspire de l'autre côté d'une frontière. */
@Mixin(value = OpenEndedPipe.class, remap = false)
public abstract class CreatePipeMixin {

    @Shadow(remap = false)
    private Level world;
    @Shadow(remap = false)
    private BlockPos pos;
    @Shadow(remap = false)
    private BlockPos outputPos;

    @Inject(method = "provideFluidToSpace", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$noFlood(FluidStack fluid, boolean simulate, CallbackInfoReturnable<Boolean> cir) {
        if (skyzer$abroad()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "removeFluidFromSpace", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$noTheft(boolean simulate, CallbackInfoReturnable<FluidStack> cir) {
        if (skyzer$abroad()) {
            cir.setReturnValue(FluidStack.EMPTY);
        }
    }

    private boolean skyzer$abroad() {
        return world != null && !TerrainGuard.machine(world, pos, outputPos, DomainAction.BUILD, "create");
    }
}
