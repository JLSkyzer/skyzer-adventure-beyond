package fr.eriniumgroup.skyzer.mixin.bridge;

import com.simibubi.create.content.contraptions.glue.SuperGlueSelectionPacket;
import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import net.minecraft.core.BlockPos;
import net.minecraftforge.network.NetworkEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Create : on ne colle pas les blocs du voisin. */
@Mixin(value = SuperGlueSelectionPacket.class, remap = false)
public abstract class CreateGlueMixin {

    @Shadow(remap = false)
    private BlockPos from;
    @Shadow(remap = false)
    private BlockPos to;

    @Inject(method = "lambda$handle$0", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$ownBlocks(NetworkEvent.Context context, CallbackInfo ci) {
        if (context.getSender() != null && !ModBridge.box(context.getSender(), from, to)) {
            ci.cancel();
        }
    }
}
