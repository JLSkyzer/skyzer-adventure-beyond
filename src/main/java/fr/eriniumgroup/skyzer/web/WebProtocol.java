package fr.eriniumgroup.skyzer.web;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.IOException;
import java.io.StringReader;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** Règles du protocole page ↔ serveur (§14 bis, §16) : noms, tailles, JSON strict. Logique pure, testable sans jeu. */
public final class WebProtocol {

    /** Action page → serveur, en caractères. */
    public static final int MAX_ACTION_CHARS = 32_768;
    /** Un paquet d'état serveur → page, en caractères ; au-delà, l'état part en plusieurs morceaux ({@link WebParts}). */
    public static final int MAX_STATE_CHARS = 262_144;
    /** Un état recollé. */
    public static final int MAX_JOINED_CHARS = 64 * MAX_STATE_CHARS;
    /** Dans un état complet : les clés absentes que la page garde de son état précédent. */
    public static final String KEEP = "_keep";
    /** Imbrication maximale d'un JSON accepté (l'objet racine compte pour 1). */
    public static final int MAX_DEPTH = 64;

    private static final Pattern SCREEN = Pattern.compile("[a-z0-9_]{1,32}");
    private static final Pattern ACTION = Pattern.compile("[a-z0-9_:.-]{1,32}");
    private static final Gson GSON = new Gson();

    private WebProtocol() {}

    public static boolean validScreen(String s) {
        return s != null && SCREEN.matcher(s).matches();
    }

    public static boolean validAction(String s) {
        return s != null && ACTION.matcher(s).matches();
    }

    /**
     * Lit un objet JSON, strictement : rien après l'objet, pas de syntaxe tolérante, taille et profondeur bornées.
     * Vide si le texte ne répond pas à toutes ces règles.
     */
    public static Optional<JsonObject> parseObject(String json, int maxChars) {
        if (json == null || json.length() > maxChars) {
            return Optional.empty();
        }
        try (JsonReader reader = new JsonReader(new StringReader(json))) {
            reader.setLenient(false);
            JsonElement root = GSON.getAdapter(JsonElement.class).read(reader);
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                return Optional.empty();
            }
            if (root == null || !root.isJsonObject() || depth(root) > MAX_DEPTH) {
                return Optional.empty();
            }
            return Optional.of(root.getAsJsonObject());
        } catch (IOException | RuntimeException | StackOverflowError e) {
            return Optional.empty();
        }
    }

    private static int depth(JsonElement e) {
        if (e.isJsonObject()) {
            int max = 0;
            for (Map.Entry<String, JsonElement> en : e.getAsJsonObject().entrySet()) {
                max = Math.max(max, depth(en.getValue()));
            }
            return 1 + max;
        }
        if (e.isJsonArray()) {
            int max = 0;
            JsonArray a = e.getAsJsonArray();
            for (JsonElement x : a) {
                max = Math.max(max, depth(x));
            }
            return 1 + max;
        }
        return 0;
    }
}
