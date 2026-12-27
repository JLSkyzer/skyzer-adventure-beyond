package fr.eriniumgroup.skyzer.web;

import java.util.List;

/** Menu d'un écran hybride : les cases sont celles du jeu, la page dessine le reste (implémenté par le conteneur). */
public interface HybridMenu {
    String webScreen();

    int panelWidth();

    int panelHeight();

    List<WebSlotZone> zones();

    /** Largeur (unités d'interface) d'un panneau latéral dessiné par la page, 0 s'il n'y en a pas. */
    default int sideWidth() {
        return 0;
    }

    /** Vrai : le panneau latéral commence à la hauteur du cadre au lieu de remonter pour montrer plus de contenu. */
    default boolean sideAligned() {
        return false;
    }
}
