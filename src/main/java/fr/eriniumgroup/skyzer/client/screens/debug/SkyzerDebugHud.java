package fr.eriniumgroup.skyzer.client.screens.debug;

import fr.eriniumgroup.skyzer.screens.ScreensClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;

/**
 * F3 en cartes : en tout dernier ({@code LOWEST}), les lignes de tout le monde sont reprises, rangées et redessinées.
 * Le F3 reste celui de Minecraft : {@code reducedDebugInfo} est respecté.
 */
public final class SkyzerDebugHud {

    private SkyzerDebugHud() {}

    public static void onDebugText(CustomizeGuiOverlayEvent.DebugText e) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.renderDebug || !ScreensClientConfig.get(ScreensClientConfig.ENABLED)
                || !ScreensClientConfig.get(ScreensClientConfig.F3_CARDS)) {
            return;
        }
        if (mc.options.hideGui) {
            e.getLeft().clear();
            e.getRight().clear();
            return;
        }
        DebugLines.Classified classified = DebugLines.classify(e.getLeft(), e.getRight(), mc.showOnlyReducedInfo());
        DebugCards.draw(e.getGuiGraphics(), classified, ClientDebugSummary.latest().orElse(null));
        // vidées après le dessin : si celui-ci échoue, le F3 de Minecraft reste
        e.getLeft().clear();
        e.getRight().clear();
    }
}
