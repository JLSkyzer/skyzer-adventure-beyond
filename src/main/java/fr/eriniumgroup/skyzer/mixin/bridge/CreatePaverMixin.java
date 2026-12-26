package fr.eriniumgroup.skyzer.mixin.bridge;

import com.simibubi.create.content.trains.track.TrackPaver;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.MachineScope;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Create : le rouleau pave aussi sur les côtés ; il s'arrête à la frontière. */
@Mixin(value = TrackPaver.class, remap = false)
public abstract class CreatePaverMixin {

    @Inject(method = "placeBlockIfFree", at = @At("HEAD"), cancellable = true, remap = false)
    private static void skyzer$stopAtBorder(Level level, BlockPos pos, BlockState state, boolean simulate, CallbackInfoReturnable<Boolean> cir) {
        // sans machine active, c'est un joueur qui pose des rails : l'événement de pose l'a déjà contrôlé
        if (MachineScope.active() && !MachineScope.allows(level, pos, DomainAction.BUILD, "create")) {
            cir.setReturnValue(false);
        }
    }
}
