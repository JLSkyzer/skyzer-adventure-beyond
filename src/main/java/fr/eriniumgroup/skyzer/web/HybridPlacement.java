package fr.eriniumgroup.skyzer.web;

import org.jetbrains.annotations.Nullable;

/**
 * Placement d'un écran hybride dans la fenêtre, en unités d'interface. Calcul pur (aucun type client), épinglé par
 * {@code HybridPlacementTest} : le cadre et son panneau latéral tiennent entièrement dans la fenêtre.
 *
 * @param frameX bord gauche du cadre du conteneur
 * @param frameY bord haut du cadre
 * @param side   panneau latéral, {@code null} s'il n'y en a pas
 */
public record HybridPlacement(int frameX, int frameY, @Nullable Side side) {

    private static final int GAP = 8;
    private static final int MARGIN = 4;
    /** Hauteur (unités du panneau) qu'un panneau non défilant doit pouvoir montrer en entier. */
    private static final int SIDE_MIN_CONTENT = 205;
    /** Hauteur (unités du panneau) visée avant de remonter le panneau plus haut que le cadre. */
    private static final int SIDE_WANTED = 320;

    /** Rectangle du panneau latéral et réduction appliquée à son contenu. */
    public record Side(int x, int y, int w, int h, double zoom) {}

    /**
     * Sans panneau latéral, le cadre est centré. Avec, c'est la paire panneau + cadre qui est centrée, le panneau à
     * gauche, réduit seulement si la fenêtre est trop étroite ; sa hauteur est bornée à la fenêtre (la page défile).
     */
    public static HybridPlacement of(int guiW, int guiH, int frameW, int frameH, int sideW) {
        return of(guiW, guiH, frameW, frameH, sideW, false);
    }

    /** @param aligned le panneau commence à la hauteur du cadre */
    public static HybridPlacement of(int guiW, int guiH, int frameW, int frameH, int sideW, boolean aligned) {
        int frameY = (guiH - frameH) / 2;
        if (sideW <= 0) {
            return new HybridPlacement((guiW - frameW) / 2, frameY, null);
        }
        int space = guiW - frameW - GAP - 2 * MARGIN;
        double zoom = Math.min(1.0, Math.min(space / (double) sideW, (guiH - 2 * MARGIN) / (double) SIDE_MIN_CONTENT));
        int w = (int) Math.floor(sideW * zoom);
        int x = (guiW - (w + GAP + frameW)) / 2;
        int y = aligned ? Math.max(1, frameY) : Math.max(MARGIN, Math.min(frameY + GAP, guiH - MARGIN - (int) Math.round(SIDE_WANTED * zoom)));
        return new HybridPlacement(x + w + GAP, frameY, new Side(x, y, w, guiH - (aligned ? 1 : MARGIN) - y, zoom));
    }
}
