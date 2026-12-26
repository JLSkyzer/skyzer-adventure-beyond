package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.eriniumgroup.skyzer.client.compat.xaero.MinimapDomains;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import xaero.common.minimap.highlight.HighlighterRegistry;
import xaero.hud.minimap.module.MinimapSession;

/** Minicarte de Xaero : même besoin que pour la carte. */
@Mixin(value = MinimapSession.class, remap = false)
public abstract class XaeroMinimapMixin {

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lxaero/common/minimap/highlight/HighlighterRegistry;end()V"), remap = false, require = 0)
    private void skyzer$domains(HighlighterRegistry registry, Operation<Void> end) {
        registry.register(new MinimapDomains());
        end.call(registry);
    }
}
