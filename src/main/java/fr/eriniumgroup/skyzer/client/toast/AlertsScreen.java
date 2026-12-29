package fr.eriniumgroup.skyzer.client.toast;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.client.web.PageWebScreen;

/** Page {@code alerts}, sans serveur : les alertes que ce client a reçues. */
public final class AlertsScreen extends PageWebScreen {

    public AlertsScreen() {
        super("alerts", new JsonObject(), null);
        host().local(true);
        host().state(AlertLog.state());
    }

    @Override
    public void onPageMessage(String action, JsonObject payload) {}
}
