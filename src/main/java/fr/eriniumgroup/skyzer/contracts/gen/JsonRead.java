package fr.eriniumgroup.skyzer.contracts.gen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Lecture stricte des fichiers des Contrats : un champ absent prend sa valeur par défaut, un champ présent mais faux
 * lève {@link IllegalArgumentException} (le fichier entier est alors refusé, jamais réécrit).
 */
public final class JsonRead {

    private JsonRead() {}

    public static JsonObject object(JsonElement e, String where) {
        if (e == null || !e.isJsonObject()) {
            throw new IllegalArgumentException(where + " : objet attendu");
        }
        return e.getAsJsonObject();
    }

    public static JsonArray array(JsonElement e, String where) {
        if (e == null || !e.isJsonArray()) {
            throw new IllegalArgumentException(where + " : tableau attendu");
        }
        return e.getAsJsonArray();
    }

    public static String string(JsonElement e, String where) {
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException(where + " : texte attendu");
        }
        return e.getAsString();
    }

    public static double number(JsonElement e, String where, double min, double max) {
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException(where + " : nombre attendu");
        }
        double v = e.getAsDouble();
        if (!(v >= min && v <= max)) {
            throw new IllegalArgumentException(where + " : hors bornes (" + min + " à " + max + ")");
        }
        return v;
    }

    public static long integer(JsonElement e, String where, long min, long max) {
        double v = number(e, where, min, max);
        if (v != Math.floor(v)) {
            throw new IllegalArgumentException(where + " : entier attendu");
        }
        return (long) v;
    }

    public static long integer(JsonObject o, String key, long def, long min, long max) {
        return o.has(key) ? integer(o.get(key), key, min, max) : def;
    }

    public static List<String> strings(JsonElement e, String where) {
        List<String> out = new ArrayList<>();
        for (JsonElement c : array(e, where)) {
            out.add(string(c, where));
        }
        return out;
    }

    public static List<String> strings(JsonObject o, String key) {
        return o.has(key) ? strings(o.get(key), key) : new ArrayList<>();
    }

    public static Set<String> stringSet(JsonObject o, String key) {
        return new LinkedHashSet<>(strings(o, key));
    }

    public static Map<String, Integer> intMap(JsonObject o, String key, int min, int max) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (o.has(key)) {
            for (Map.Entry<String, JsonElement> e : object(o.get(key), key).entrySet()) {
                out.put(e.getKey(), (int) integer(e.getValue(), key + "." + e.getKey(), min, max));
            }
        }
        return out;
    }
}
