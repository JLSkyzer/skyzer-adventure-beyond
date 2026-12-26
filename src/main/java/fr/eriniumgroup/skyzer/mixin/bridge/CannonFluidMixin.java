package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.MachineScope;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Create Big Cannons : l'obus liquide n'allume rien chez le voisin. */
@Pseudo
@Mixin(targets = "rbasamoyai.createbigcannons.munitions.big_cannon.fluid_shell.DefaultFluidCompat", remap = false)
public abstract class CannonFluidMixin {

    @Inject(method = {"spawnFire", "douseFire"}, at = @At("HEAD"), cancellable = true, remap = false)
    private static void skyzer$noFire(BlockPos pos, @Coerce Object burst, Level level, CallbackInfo ci) {
        if (!MachineScope.allows(level, pos, DomainAction.BUILD, "createbigcannons")) {
            ci.cancel();
        }
    }
}
