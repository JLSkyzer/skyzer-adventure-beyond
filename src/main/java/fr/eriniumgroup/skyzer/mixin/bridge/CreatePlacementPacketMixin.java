package fr.eriniumgroup.skyzer.mixin.bridge;

import com.simibubi.create.content.kinetics.mechanicalArm.ArmPlacementPacket;
import com.simibubi.create.content.logistics.depot.EjectorPlacementPacket;
import com.simibubi.create.content.logistics.packagePort.PackagePortPlacementPacket;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Create : régler à distance un bras, un éjecteur ou un port à colis demande le droit de construire chez lui. */
@Mixin(value = {ArmPlacementPacket.class, EjectorPlacementPacket.class, PackagePortPlacementPacket.class}, remap = false)
public abstract class CreatePlacementPacketMixin {

    @Shadow(remap = false)
    private BlockPos pos;

    @Inject(method = {"lambda$handle$0", "lambda$handle$1"}, at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$ownMachine(NetworkEvent.Context context, CallbackInfo ci) {
        ServerPlayer p = context.getSender();
        if (p != null && pos != null && !TerrainGuard.check(p.level(), pos, p, DomainAction.BUILD)) {
            ci.cancel();
        }
    }
}
