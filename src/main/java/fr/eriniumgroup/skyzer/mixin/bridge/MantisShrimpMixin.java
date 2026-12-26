package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Alex's Mobs : la crevette-mante casse des blocs sur ordre de son maître. */
@Pseudo
@Mixin(targets = "com.github.alexthe666.alexsmobs.entity.ai.MantisShrimpAIBreakBlocks", remap = false)
public abstract class MantisShrimpMixin {

    @Shadow(remap = false)
    private BlockPos destinationBlock;

    @Inject(method = "breakBlock", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$ownReef(CallbackInfo ci) {
        Entity shrimp = ModBridge.field(this, "mantisShrimp") instanceof Entity e ? e : null;
        if (destinationBlock != null && shrimp != null && !TerrainGuard.allows(shrimp.level(), destinationBlock, Actor.of(shrimp), DomainAction.BUILD)) {
            ci.cancel();
        }
    }
}
