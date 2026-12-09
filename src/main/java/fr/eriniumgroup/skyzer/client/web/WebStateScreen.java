package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonObject;

/** Un écran qui reçoit l'état du serveur : {@link WebScreen} et {@code HybridWebScreen}. */
public interface WebStateScreen {

    String screenId();

    void onState(JsonObject state);

    void onPatch(JsonObject patch);
}
