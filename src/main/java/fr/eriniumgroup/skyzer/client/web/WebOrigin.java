package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import org.jetbrains.annotations.Nullable;

/**
 * D'où l'on vient : une page ouverte depuis le menu Échap y ramène, et celles qu'elle ouvre aussi ; les autres rendent le jeu.
 */
public final class WebOrigin {

    /** Temps laissé au serveur pour ouvrir la page demandée. */
    private static final long WAIT_MS = 5_000;
    /** Temps pendant lequel une page fermée par le serveur transmet son origine à la suivante. */
    private static final long NEXT_MS = 500;

    @Nullable private static JsonObject card;
    private static long until;
    private static boolean leaving;

    private WebOrigin() {}

    /** Le menu vient de demander une page ; {@code rect} = la carte cliquée, en parts de la fenêtre. */
    public static void fromMenu(@Nullable JsonObject rect) {
        card = rect == null ? new JsonObject() : rect;
        until = System.currentTimeMillis() + WAIT_MS;
    }

    /** Ce que la page qui s'ouvre doit savoir, ou {@code null} si elle ne vient pas du menu. */
    @Nullable
    static JsonObject take() {
        if (leaving) {
            return null; // le menu lui-même revient
        }
        JsonObject mine = null;
        if (System.currentTimeMillis() < until) {
            mine = card;
        } else if (Minecraft.getInstance().screen instanceof WebStateScreen s && s.host().menuCard() != null) {
            mine = new JsonObject();
        }
        until = 0;
        return mine;
    }

    /** Page venue du menu fermée sans que le joueur l'ait demandé : la suivante garde l'origine. */
    static void passOn() {
        if (System.currentTimeMillis() >= until) {
            card = new JsonObject();
            until = System.currentTimeMillis() + NEXT_MS;
        }
    }

    /** Le joueur sort de la page : retour au menu ou au jeu. */
    static void leave(WebPageHost host) {
        boolean menu = host.menuCard() != null;
        until = 0;
        Minecraft mc = Minecraft.getInstance();
        leaving = true;
        try {
            mc.setScreen(menu && mc.level != null ? new PauseScreen(true) : null);
        } finally {
            leaving = false;
        }
    }
}
