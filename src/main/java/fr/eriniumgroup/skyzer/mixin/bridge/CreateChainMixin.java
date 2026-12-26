package fr.eriniumgroup.skyzer.mixin.bridge;

import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorConnectionPacket;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Create : on ne relie pas un convoyeur à chaîne du voisin. */
@Mixin(value = ChainConveyorConnectionPacket.class, remap = false)
public abstract class CreateChainMixin {

    @Shadow(remap = false)
    private BlockPos targetPos;

    @Inject(method = "applySettings(Lnet/minecraft/server/level/ServerPlayer;Lcom/simibubi/create/content/kinetics/chainConveyor/ChainConveyorBlockEntity;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$bothEnds(ServerPlayer player, ChainConveyorBlockEntity be, CallbackInfo ci) {
        if (!TerrainGuard.check(player.level(), be.getBlockPos(), player, DomainAction.BUILD) || !TerrainGuard.check(player.level(), targetPos, player, DomainAction.BUILD)) {
            ci.cancel();
        }
    }
}
