package fr.eriniumgroup.skyzer.mixin.domain;

import fr.eriniumgroup.skyzer.protection.guard.MachineScope;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Domaines : retient quel bloc est en train d'agir, pour savoir d'où vient une casse sans auteur. */
@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
public abstract class TickingBlockMixin {

    @Shadow
    @Final
    private BlockEntity blockEntity;

    @Inject(method = "tick", at = @At("HEAD"))
    private void skyzer$enter(CallbackInfo ci) {
        if (blockEntity.getLevel() != null && !blockEntity.getLevel().isClientSide) {
            MachineScope.block(blockEntity);
        }
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void skyzer$leave(CallbackInfo ci) {
        if (blockEntity.getLevel() != null && !blockEntity.getLevel().isClientSide) {
            MachineScope.block(null);
        }
    }
}
