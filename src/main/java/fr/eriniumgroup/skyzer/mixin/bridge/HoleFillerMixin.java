package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.domain.DomainIndex;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import java.util.Vector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Rebouche-trous : le remblai s'arrête à la frontière. */
@Pseudo
@Mixin(targets = "com.dannyboythomas.hole_filler_mod.util.HoleUtil", remap = false)
public abstract class HoleFillerMixin {

    @ModifyReturnValue(method = {"GetHole(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/Vec3i;Lnet/minecraft/world/entity/player/Player;Ljava/util/function/Function;)Ljava/util/Vector;", "GetWaterHole", "GetLightPositions"}, at = @At("RETURN"), remap = false)
    private static Vector<Vec3i> skyzer$ownHole(Vector<Vec3i> hole, @Local(argsOnly = true) Level level, @Local(argsOnly = true) Vec3i start) {
        if (hole != null && !DomainIndex.isEmpty()) {
            hole.removeIf(p -> !TerrainGuard.machine(level, new BlockPos(start), new BlockPos(p), DomainAction.BUILD, "hole_filler_mod"));
        }
        return hole;
    }
}
