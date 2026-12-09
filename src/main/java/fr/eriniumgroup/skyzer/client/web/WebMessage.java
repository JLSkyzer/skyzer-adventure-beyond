package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.web.WebProtocol;

import java.util.Optional;

/** Message page → jeu : {@code {"a":"<action>","p":{…}}}, validé avant d'être envoyé au serveur. */
public final class WebMessage {

    private WebMessage() {}

    public static Optional<JsonObject> parse(String raw) {
        Optional<JsonObject> o = WebProtocol.parseObject(raw, WebProtocol.MAX_ACTION_CHARS);
        if (o.isEmpty()) {
            return Optional.empty();
        }
        JsonElement a = o.get().get("a");
        if (a == null || !a.isJsonPrimitive() || !a.getAsJsonPrimitive().isString()
                || !WebProtocol.validAction(a.getAsString())) {
            return Optional.empty();
        }
        JsonElement p = o.get().get("p");
        if (p != null && !p.isJsonObject()) {
            return Optional.empty();
        }
        return o;
    }
}
