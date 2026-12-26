package fr.eriniumgroup.skyzer.client.screens.pause;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.client.web.WebAvailability;
import fr.eriniumgroup.skyzer.screens.ScreensClientConfig;
import fr.eriniumgroup.skyzer.web.WebClientConfig;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.client.event.ScreenEvent;

/**
 * Remplace le menu Échap (classe exacte, jamais la pause sans menu de F3 + Échap) par celui du mod. Si la page échoue, le
 * menu de Minecraft reste pour toute la session : on doit toujours pouvoir quitter.
 */
public final class PauseEvents {

    private static boolean failed;

    private PauseEvents() {}

    public static void onOpening(ScreenEvent.Opening e) {
        // un mod qui revient à son écran parent rend un menu déjà retiré, dont la vue est fermée
        if (e.getNewScreen() instanceof SkyzerPauseScreen old && old.retired()) {
            e.setNewScreen(new PauseScreen(true));
        }
        if (e.getNewScreen() == null || e.getNewScreen().getClass() != PauseScreen.class || !hasMenu(e.getNewScreen().getTitle().getContents())
                || !wanted()) {
            return;
        }
        try {
            e.setNewScreen(SkyzerPauseScreen.create((PauseScreen) e.getNewScreen()));
        } catch (RuntimeException | LinkageError error) {
            fail(error.toString());
        }
    }

    private static boolean hasMenu(Object title) {
        return title instanceof TranslatableContents t && t.getKey().equals("menu.game");
    }

    private static boolean wanted() {
        try {
            return !failed && ScreensClientConfig.get(ScreensClientConfig.ENABLED) && ScreensClientConfig.get(ScreensClientConfig.PAUSE_ENABLED)
                    && WebClientConfig.ENABLED.get() && WebAvailability.isReady();
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    static void fail(String reason) {
        failed = true;
        SkyzerBeyond.LOGGER.warn("[skyzer_beyond] pause menu unavailable, falling back to Minecraft's: {}", reason);
    }
}
