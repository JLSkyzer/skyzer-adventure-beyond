package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.client.screens.tab.PlayerListHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Server Tab Info dessine sa liste des joueurs et, avec Ctrl + Tab, celle des TPS par monde. Les deux sont dans notre liste :
 * les siennes ne s'affichent que si la nôtre est coupée.
 */
@Pseudo
@Mixin(targets = {"com.black_dog20.servertabinfo.client.overlays.TpsListOverlay",
        "com.black_dog20.servertabinfo.client.overlays.PlayerListOverlay"}, remap = false)
public abstract class ServerTabInfoMixin {

    @Inject(method = "doRender", at = @At("HEAD"), cancellable = true, remap = false)
    private void skyzer$ours(CallbackInfoReturnable<Boolean> cir) {
        if (PlayerListHud.enabled()) {
            cir.setReturnValue(false);
        }
    }
}
