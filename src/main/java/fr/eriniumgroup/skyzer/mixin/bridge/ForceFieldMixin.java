package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.datafixers.util.Pair;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** MFFS : un champ de force ne se projette pas chez le voisin. */
@Pseudo
@Mixin(targets = "dev.su5ed.mffs.blockentity.ProjectorBlockEntity", remap = false)
public abstract class ForceFieldMixin {

    @ModifyReturnValue(method = "canProjectPos", at = @At("RETURN"), remap = false)
    private Pair<BlockState, Boolean> skyzer$stopAtBorder(Pair<BlockState, Boolean> original, BlockPos pos) {
        BlockEntity self = (BlockEntity) (Object) this;
        return original.getSecond() && !TerrainGuard.machine(self.getLevel(), self.getBlockPos(), pos, DomainAction.BUILD, "mffs") ? Pair.of(original.getFirst(), false) : original;
    }
}
