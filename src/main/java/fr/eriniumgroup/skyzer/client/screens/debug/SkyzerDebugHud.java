package fr.eriniumgroup.skyzer.client.screens.debug;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.screens.ScreensClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;

/**
 * F3 en cartes : en tout dernier ({@code LOWEST}), les lignes de tout le monde sont reprises, rangées et redessinées.
 * Le F3 reste celui de Minecraft : {@code reducedDebugInfo} est respecté. Si le dessin échoue, les cartes sont
 * coupées jusqu'à la fin de la session.
 */
public final class SkyzerDebugHud {

    private static boolean broken;

    private SkyzerDebugHud() {}

    public static void onDebugText(CustomizeGuiOverlayEvent.DebugText e) {
        Minecraft mc = Minecraft.getInstance();
        if (broken || !mc.options.renderDebug || !ScreensClientConfig.get(ScreensClientConfig.ENABLED)
                || !ScreensClientConfig.get(ScreensClientConfig.F3_CARDS)) {
            return;
        }
        if (mc.options.hideGui) {
            e.getLeft().clear();
            e.getRight().clear();
            return;
        }
        try {
            DebugLines.Classified classified = DebugLines.classify(e.getLeft(), e.getRight(), mc.showOnlyReducedInfo());
            DebugCards.draw(e.getGuiGraphics(), classified, ClientDebugSummary.latest().orElse(null));
        } catch (RuntimeException | LinkageError error) {
            broken = true;
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] F3 cards off for this session, Minecraft's F3 is back", error);
            return;
        }
        // vidées après le dessin : si celui-ci échoue, le F3 de Minecraft reste
        e.getLeft().clear();
        e.getRight().clear();
    }
}
