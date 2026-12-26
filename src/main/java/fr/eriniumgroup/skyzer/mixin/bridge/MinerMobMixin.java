package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** EnhancedAI : les monstres creusent vers leur cible, mais pas dans un Domaine. */
@Pseudo
@Mixin(targets = "insane96mcp.enhancedai.modules.mobs.miner.MineTowardsTargetGoal", remap = false)
public abstract class MinerMobMixin {

    @Shadow(remap = false)
    @Final
    private Mob miner;
    @Shadow(remap = false)
    @Final
    private List<BlockPos> targetBlocks;

    @Inject(method = "m_8036_", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$notHere(CallbackInfoReturnable<Boolean> cir) {
        LivingEntity target = miner.getTarget();
        if (!TerrainGuard.free(miner.level(), miner.blockPosition()) || target != null && !TerrainGuard.free(miner.level(), target.blockPosition())) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "fillTargetBlocks", at = @At("RETURN"), remap = false)
    private void skyzer$notThere(CallbackInfo ci) {
        targetBlocks.removeIf(p -> !TerrainGuard.free(miner.level(), p));
    }
}
