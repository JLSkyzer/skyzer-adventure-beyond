package fr.eriniumgroup.skyzer.web;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;

import java.util.Map;

/** JSON Merge Patch (RFC 7386) : nouvelle copie, entrées inchangées, tableaux remplacés. */
public final class WebJsonMergePatch {

    private WebJsonMergePatch() {}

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
