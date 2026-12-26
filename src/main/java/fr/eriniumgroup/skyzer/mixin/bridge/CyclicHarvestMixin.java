package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.MachineScope;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cyclic : moissonneuse et faux, case par case. */
@Pseudo
@Mixin(targets = "com.lothrazar.cyclic.util.HarvestUtil", remap = false)
public abstract class CyclicHarvestMixin {

    @Inject(method = "tryHarvestSingle", at = @At("HEAD"), cancellable = true, remap = false)
    private static void skyzer$machine(Level level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!MachineScope.allows(level, pos, DomainAction.BUILD, "cyclic")) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "harvestByScytheType", at = @At("HEAD"), cancellable = true, remap = false)
    private static void skyzer$scythe(Level level, Player player, BlockPos pos, @Coerce Object type, CallbackInfoReturnable<Boolean> cir) {
        if (!TerrainGuard.allows(level, pos, Actor.of(player), DomainAction.BUILD)) {
            cir.setReturnValue(false);
        }
    }
}
