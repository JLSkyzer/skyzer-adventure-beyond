package com.cinemamod.mcef;

import com.cinemamod.mcef.listeners.MCEFCursorChangeListener;
import com.mojang.blaze3d.systems.RenderSystem;

/** Le navigateur d'Erinium MCEF sous le nom officiel : clavier, souris, taille et peinture viennent de lui tels quels. */
public class MCEFBrowser extends fr.eriniumgroup.mcef.client.MCEFBrowser {

    private MCEFRenderer view;

    public MCEFBrowser(MCEFClient client, String url, boolean transparent) {
        super(client.real, url, transparent);
    }

    @Override
    public MCEFRenderer getRenderer() {
        if (view == null) {
            view = new MCEFRenderer(super.getRenderer());
        }
        return view;
    }

    public void setCursorChangeListener(MCEFCursorChangeListener listener) {
        super.setCursorChangeListener(listener::onCursorChange);
    }

    /**
     * WebDisplays ferme par cette méthode, qui laisserait la page inscrite chez Erinium MCEF (et sa texture en mémoire).
     * On passe par sa vraie fermeture, sans son retour au curseur normal : il ferait apparaître la souris en plein jeu.
     * À l'arrêt du jeu, Chromium ferme les pages restantes depuis un autre fil : effacer une texture y tue la JVM.
     */
    @Override
    public void close(boolean force) {
        super.setCursorChangeListener(id -> {});
        if (RenderSystem.isOnRenderThread()) {
            super.close();
        } else {
            super.close(force);
        }
    }
}
