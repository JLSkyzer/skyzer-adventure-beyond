package fr.eriniumgroup.skyzer.web;

import javax.annotation.Nullable;

/** Écran dont la page dessine un panneau latéral : JEI s'en écarte (client.compat.jei). */
public interface SideAreaScreen {
    /** {@code {x, y, largeur, hauteur}} du panneau latéral en unités d'interface, ou {@code null}. */
    @Nullable
    int[] sideArea();
}
