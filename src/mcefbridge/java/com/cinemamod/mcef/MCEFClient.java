package com.cinemamod.mcef;

import org.cef.CefClient;
import org.cef.handler.CefContextMenuHandler;
import org.cef.handler.CefDisplayHandler;
import org.cef.handler.CefLoadHandler;

/** Ajoute aux listes du client partagé : ne remplace jamais un gestionnaire posé par un autre mod. */
public class MCEFClient {

    final fr.eriniumgroup.mcef.client.MCEFClient real;

    MCEFClient(fr.eriniumgroup.mcef.client.MCEFClient real) {
        this.real = real;
    }

    public CefClient getHandle() {
        return real.getHandle();
    }

    public void addLoadHandler(CefLoadHandler handler) {
        real.addLoadHandler(handler);
    }

    public void addContextMenuHandler(CefContextMenuHandler handler) {
        real.addContextMenuHandler(handler);
    }

    public void addDisplayHandler(CefDisplayHandler handler) {
        real.addDisplayHandler(handler);
    }
}
