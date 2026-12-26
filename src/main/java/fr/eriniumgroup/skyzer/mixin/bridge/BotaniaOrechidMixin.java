package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vazkii.botania.common.block.flower.functional.OrechidBlockEntity;

/** Botania : l'Orechid ne change pas la pierre du voisin. */
@Mixin(value = OrechidBlockEntity.class, remap = false)
public abstract class BotaniaOrechidMixin {

    @ModifyReturnValue(method = "getCoordsToPut", at = @At("RETURN"), remap = false)
    private BlockPos skyzer$ownStone(BlockPos pos) {
        BlockEntity self = (BlockEntity) (Object) this;
        return pos == null || TerrainGuard.machine(self.getLevel(), self.getBlockPos(), pos, DomainAction.BUILD, "botania") ? pos : null;
    }
}
