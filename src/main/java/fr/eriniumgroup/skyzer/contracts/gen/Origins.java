package fr.eriniumgroup.skyzer.contracts.gen;

import com.google.gson.JsonObject;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Profondeur de départ d'un objet selon son origine : 0 se ramasse partout, 4 demande de la chance ou un long
 * voyage. {@code natural} : bloc ou {@code #tag de bloc} vers sa profondeur ; un bloc nommé prime sur ses tags.
 */
public record Origins(int chest, int trade, int gameplay, int treasure, int boss, boolean monsters,
                      Map<String, Integer> natural) {

    /** Toute source se vaut : seul compte ce qu'on peut obtenir (calcul des Actes). */
    public static final Origins NONE = new Origins(0, 0, 0, 0, 0, false, Map.of());

    private static final Map<String, Integer> NATURAL = Map.of("#minecraft:needs_iron_tool", 2,
            "#minecraft:needs_diamond_tool", 4, "#forge:needs_netherite_tool", 4, "minecraft:obsidian", 2);

    static Origins parse(JsonObject root) {
        JsonObject o = root.has("origin_depths") ? JsonRead.object(root.get("origin_depths"), "origin_depths")
                : new JsonObject();
        Map<String, Integer> natural = new LinkedHashMap<>(NATURAL);
        if (root.has("natural_depths")) {
            natural = JsonRead.intMap(root, "natural_depths", 0, 8);
        }
        return new Origins(depth(o, "chest", 4), depth(o, "trade", 3), depth(o, "gameplay", 3),
                depth(o, "fishing_treasure", 4), depth(o, "boss", 4), true, natural);
    }

    private static int depth(JsonObject o, String key, int def) {
        return (int) JsonRead.integer(o, key, def, 0, 8);
    }

    int natural(ContentSnapshot s, String block) {
        Integer own = natural.get(block);
        if (own != null) {
            return own;
        }
        int max = 0;
        for (var e : natural.entrySet()) {
            if (e.getKey().startsWith("#") && s.blockTags()
                    .getOrDefault(e.getKey().substring(1), java.util.Set.of()).contains(block)) {
                max = Math.max(max, e.getValue());
            }
        }
        return max;
    }
}
