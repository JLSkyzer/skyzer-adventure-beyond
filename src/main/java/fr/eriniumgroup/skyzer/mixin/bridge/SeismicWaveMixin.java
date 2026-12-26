package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mutant Monsters : l'onde de choc ne casse rien dans un Domaine. */
@Pseudo
@Mixin(targets = "fuzs.mutantmonsters.core.SeismicWave", remap = false)
public abstract class SeismicWaveMixin {

    @Inject(method = "affectBlocks", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$still(Level level, Entity source, CallbackInfo ci) {
        BlockPos here = (BlockPos) (Object) this;
        if (!TerrainGuard.allows(level, here, Actor.of(source), DomainAction.BUILD)) {
            ci.cancel();
        }
    }
}
