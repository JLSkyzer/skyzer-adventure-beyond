package fr.eriniumgroup.skyzer.client.screens.loading;

import fr.eriniumgroup.skyzer.earlywindow.SharedScene;
import fr.eriniumgroup.skyzer.earlywindow.SkyzerWindow;

/**
 * Seul pont vers le jar de service. Ce jar peut manquer (non installé, ou fenêtre de Forge) : rien n'est touché
 * avant d'avoir trouvé sa classe, et toute erreur donne « pas de scène ».
 */
public final class EarlyBridge {

    private static boolean released;

    private EarlyBridge() {}

    /** Le jar de service est-il chargé (même s'il s'est replié sur Forge) ? */
    public static boolean providerLoaded() {
        try {
            Class.forName("fr.eriniumgroup.skyzer.earlywindow.SkyzerWindow", false, EarlyBridge.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    private static SharedScene scene() {
        if (released || !providerLoaded()) {
            return null;
        }
        try {
            return SkyzerWindow.scene().orElse(null);
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    public static boolean isPresent() {
        return scene() != null;
    }

    /** Fil du jeu : dessine dans le tampon lié. Rend faux si la scène n'existe plus. */
    public static boolean render(int width, int height, float progress, float uiAlpha) {
        SharedScene s = scene();
        if (s == null) {
            return false;
        }
        s.render(width, height, progress, uiAlpha);
        return true;
    }

    public static long elapsedMillis() {
        SharedScene s = scene();
        return s == null ? 0 : s.elapsedMillis();
    }

    public static boolean animations(boolean fallback) {
        SharedScene s = scene();
        return s == null ? fallback : s.animations();
    }

    /** Libère textures et programmes, une seule fois (fil du jeu). */
    public static void release() {
        SharedScene s = scene();
        if (s != null) {
            released = true;
            s.close();
        }
    }
}
