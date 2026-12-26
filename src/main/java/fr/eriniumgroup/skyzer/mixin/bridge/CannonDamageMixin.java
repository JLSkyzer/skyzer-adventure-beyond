package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.MachineScope;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Create Big Cannons : la fissure d'un bloc par éclats ou petit calibre. */
@Pseudo
@Mixin(targets = "rbasamoyai.createbigcannons.base.PartialBlockDamageManager", remap = false)
public abstract class CannonDamageMixin {

    @Inject(method = "damageBlock(Lnet/minecraft/core/BlockPos;FLnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Ljava/util/function/BiConsumer;)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$solid(BlockPos pos, float added, BlockState state, Level level, BiConsumer<Level, BlockPos> onBreak, CallbackInfoReturnable<Boolean> cir) {
        if (!MachineScope.allows(level, pos, DomainAction.BUILD, "createbigcannons")) {
            cir.setReturnValue(false);
        }
    }
}
