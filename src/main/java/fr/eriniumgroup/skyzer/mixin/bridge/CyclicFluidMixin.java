package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Cyclic : le collecteur de liquide s'arrête à la frontière. */
@Pseudo
@Mixin(targets = "com.lothrazar.cyclic.block.collectfluid.TileFluidCollect", remap = false)
public abstract class CyclicFluidMixin {

    @ModifyReturnValue(method = "getShapeFilled", at = @At("RETURN"), remap = false)
    private List<BlockPos> skyzer$ownPond(List<BlockPos> shape) {
        return ModBridge.ownOnly((BlockEntity) (Object) this, shape);
    }
}
