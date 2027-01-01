package fr.eriniumgroup.skyzer.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;

import java.util.Map;

/** JSON Merge Patch (RFC 7386) : nouvelle copie, entrées inchangées, tableaux remplacés. */
public final class WebJsonMergePatch {

    private WebJsonMergePatch() {}

    /** Comme {@link #apply}, sur place : sans recopier ce que la différence ne touche pas. {@code patch} reste intact. */
    public static void into(JsonObject target, JsonObject patch) {
        for (Map.Entry<String, JsonElement> e : patch.entrySet()) {
            if (e.getValue().isJsonNull()) {
                target.remove(e.getKey());
            } else if (e.getValue().isJsonObject() && target.get(e.getKey()) instanceof JsonObject inner) {
                into(inner, e.getValue().getAsJsonObject());
            } else {
                target.add(e.getKey(), apply(null, e.getValue()));
            }
        }
    }

    /** Complète un état complet par ce qu'il dit de garder du précédent ({@link WebProtocol#KEEP}). */
    public static void keep(JsonObject previous, JsonObject next) {
        if (next.remove(WebProtocol.KEEP) instanceof JsonArray keys) {
            for (JsonElement k : keys) {
                if (previous.has(k.getAsString()) && !next.has(k.getAsString())) {
                    next.add(k.getAsString(), previous.get(k.getAsString()));
                }
            }
        }
    }

    public static JsonElement apply(JsonElement target, JsonElement patch) {
        if (patch == null || !patch.isJsonObject()) {
            return patch == null ? JsonNull.INSTANCE : patch.deepCopy();
        }
        JsonObject result = target != null && target.isJsonObject() ? target.getAsJsonObject().deepCopy() : new JsonObject();
        for (Map.Entry<String, JsonElement> e : patch.getAsJsonObject().entrySet()) {
            if (e.getValue().isJsonNull()) {
                result.remove(e.getKey());
            } else {
                result.add(e.getKey(), apply(result.get(e.getKey()), e.getValue()));
            }
        }
        return result;
    }
}
