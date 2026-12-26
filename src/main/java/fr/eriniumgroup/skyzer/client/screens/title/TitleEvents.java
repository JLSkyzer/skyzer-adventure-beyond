package fr.eriniumgroup.skyzer.client.screens.title;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.client.screens.loading.EarlyBridge;
import fr.eriniumgroup.skyzer.client.web.WebAvailability;
import fr.eriniumgroup.skyzer.screens.ScreensClientConfig;
import fr.eriniumgroup.skyzer.web.WebClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.client.event.ScreenEvent;

/**
 * Remplace l'écran titre vanilla (classe exacte) par l'accueil, seulement quand le navigateur sert. Au moindre
 * échec de la page, l'écran vanilla reste pour toute la session : ses boutons marchent sans MCEF.
 */
public final class TitleEvents {

    private static boolean failed;

    private TitleEvents() {}

    public static void onOpening(ScreenEvent.Opening e) {
        // un mod qui revient à son écran parent peut redonner un accueil déjà retiré, resté vide
        if (e.getNewScreen() instanceof SkyzerTitleScreen old && old.retired()) {
            e.setNewScreen(wanted() ? old.fresh() : new TitleScreen());
            return;
        }
        if (e.getNewScreen() == null || e.getNewScreen().getClass() != TitleScreen.class || !wanted()) {
            return;
        }
        try {
            e.setNewScreen(SkyzerTitleScreen.create((TitleScreen) e.getNewScreen()));
        } catch (RuntimeException | LinkageError error) {
            fail(error.toString());
        }
    }

    private static boolean wanted() {
        try {
            return !failed && !Minecraft.getInstance().isDemo()
                    && ScreensClientConfig.get(ScreensClientConfig.ENABLED)
                    && ScreensClientConfig.get(ScreensClientConfig.TITLE_ENABLED)
                    && WebClientConfig.ENABLED.get()
                    && WebAvailability.isReady();
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    static void fail(String reason) {
        failed = true;
        SkyzerBeyond.LOGGER.warn("[skyzer_beyond] title page unavailable, Minecraft's title screen: {}", reason);
        EarlyBridge.release();
    }
}
