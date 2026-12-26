package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.MachineScope;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vazkii.botania.common.item.LaputaShardItem;

/** Botania : l'éclat de Laputa ne soulève pas la terre du voisin. */
@Mixin(value = LaputaShardItem.class, remap = false)
public abstract class BotaniaLaputaMixin {

    @Inject(method = "canMove", at = @At("HEAD"), cancellable = true, remap = false)
    private static void skyzer$rooted(BlockState state, Level level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!MachineScope.allows(level, pos, DomainAction.BUILD, "botania")) {
            cir.setReturnValue(false);
        }
    }
}
