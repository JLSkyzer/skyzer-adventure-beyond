package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonObject;

/** Un écran qui reçoit l'état du serveur : {@link WebScreen} et {@code HybridWebScreen}. */
public interface WebStateScreen {

    String screenId();

    WebPageHost host();

    void onState(JsonObject state);

    void onPatch(JsonObject patch);

    /** Faux quand l'écran, caché par un autre, n'a plus de raison d'attendre. */
    default boolean stillOpen() {
        return true;
    }
}
