package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import vazkii.botania.common.block.block_entity.red_string.RedStringBlockEntity;

/** Botania : la ficelle rouge ne se lie pas à un bloc du voisin. */
@Mixin(value = RedStringBlockEntity.class, remap = false)
public abstract class BotaniaRedStringMixin {

    @ModifyVariable(method = "setBinding", at = @At("HEAD"), argsOnly = true, remap = false)
    private BlockPos skyzer$ownTarget(BlockPos pos) {
        BlockEntity self = (BlockEntity) (Object) this;
        return pos == null || self.getLevel() == null || TerrainGuard.machine(self.getLevel(), self.getBlockPos(), pos, DomainAction.CONTAINER, "botania") ? pos : null;
    }
}
