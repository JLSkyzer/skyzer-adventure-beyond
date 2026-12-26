package fr.eriniumgroup.skyzer.mixin.bridge;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.eriniumgroup.skyzer.client.compat.xaero.MapDomains;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import xaero.map.WorldMapSession;
import xaero.map.highlight.HighlighterRegistry;

/** Carte de Xaero : la liste des surbrillances se ferme dans cette méthode, sans événement pour s'y ajouter avant. */
@Mixin(value = WorldMapSession.class, remap = false)
public abstract class XaeroMapMixin {

    @WrapOperation(method = "init", at = @At(value = "INVOKE", target = "Lxaero/map/highlight/HighlighterRegistry;end()V"), remap = false, require = 0)
    private void skyzer$domains(HighlighterRegistry registry, Operation<Void> end) {
        registry.register(new MapDomains());
        end.call(registry);
    }
}
