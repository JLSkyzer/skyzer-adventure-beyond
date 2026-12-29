package com.cinemamod.mcef;

import com.cinemamod.mcef.listeners.MCEFInitListener;

/** Même entrée que le MCEF officiel, servie par le client de Chromium d'Erinium MCEF. */
public final class MCEF {

    private static MCEFApp app;
    private static MCEFClient client;

    private MCEF() {}

    public static void scheduleForInit(MCEFInitListener task) {
        fr.eriniumgroup.mcef.client.MCEF.scheduleForInit(task::onInit);
    }

    public static boolean isInitialized() {
        return fr.eriniumgroup.mcef.client.MCEF.isInitialized();
    }

    /** Lève une {@link RuntimeException} si Chromium n'est pas démarré, comme l'officiel. */
    public static synchronized MCEFApp getApp() {
        var real = fr.eriniumgroup.mcef.client.MCEF.getApp();
        if (app == null) {
            app = new MCEFApp(real.getHandle());
        }
        return app;
    }

    /** Lève une {@link RuntimeException} si Chromium n'est pas démarré, comme l'officiel. */
    public static synchronized MCEFClient getClient() {
        var real = fr.eriniumgroup.mcef.client.MCEF.getClient();
        if (client == null) {
            client = new MCEFClient(real);
        }
        return client;
    }
}
