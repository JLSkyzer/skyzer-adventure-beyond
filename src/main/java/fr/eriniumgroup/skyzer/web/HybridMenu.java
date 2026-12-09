package fr.eriniumgroup.skyzer.web;

import java.util.List;

/** Menu d'un écran hybride : les cases sont celles du jeu, la page dessine le reste (implémenté par le conteneur). */
public interface HybridMenu {
    String webScreen();

    int panelWidth();

    int panelHeight();

    List<WebSlotZone> zones();
}
