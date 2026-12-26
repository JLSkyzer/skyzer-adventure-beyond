package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.crew.CrewIndex;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

/** Une tourelle TaCZ ne vise ni l'Équipage de son propriétaire, ni ses alliés. */
@Pseudo
@Mixin(targets = "com.entropy.tacz_turrets.turret.TurretEntity", remap = false)
public abstract class TaczTurretMixin {

    @Shadow(remap = false)
    public UUID owner;

    @Inject(method = "isPartyAlly", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$crew(MinecraftServer server, UUID target, CallbackInfoReturnable<Boolean> cir) {
        if (owner != null && (CrewIndex.sameCrew(owner, target) || CrewIndex.allied(owner, target))) {
            cir.setReturnValue(true);
        }
    }
}
