package fr.eriniumgroup.skyzer.client.web;

import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

/**
 * Écran caché par celui d'un autre mod (recettes de JEI) alors qu'il reste ouvert : sa page vit et reçoit toujours l'état, on
 * y revient telle quelle.
 */
final class WebCovered {

    @Nullable private static WebStateScreen screen;

    private WebCovered() {}

    static void hold(WebStateScreen s) {
        if (screen != null && screen != s) {
            screen.host().close();
        }
        screen = s;
    }

    static void back(WebStateScreen s) {
        if (screen == s) {
            screen = null;
        }
    }

    @Nullable
    static WebStateScreen current() {
        return screen;
    }

    /** Le joueur est parti ailleurs : personne d'autre ne fermera cette page. */
    static void tick() {
        if (screen != null) {
            var now = Minecraft.getInstance().screen;
            if (now == null || now instanceof WebStateScreen || !screen.stillOpen()) {
                screen.host().close();
                screen = null;
            }
        }
    }
}
