package fr.eriniumgroup.skyzer.world.fauna.census;

import java.util.Map;
import java.util.TreeMap;

/** Décompte des mobs par catégorie d'apparition, les nôtres à part (pur). */
public final class CensusReport {

    private static final String OURS = "skyzer_beyond";
    /** Ordre des colonnes CSV. */
    public static final String[] CATEGORIES = {"monster", "creature", "ambient"};

    private final Map<String, int[]> counts = new TreeMap<>();

    public void add(String category, String namespace) {
        counts.computeIfAbsent(category, k -> new int[2])[OURS.equals(namespace) ? 0 : 1]++;
    }

    public int count(String category, boolean ours) {
        int[] c = counts.get(category);
        return c == null ? 0 : c[ours ? 0 : 1];
    }

    /** {@code tick,monster_autres,monster_nôtres,creature_autres,…} */
    public String toCsvLine(long gameTime) {
        StringBuilder out = new StringBuilder().append(gameTime);
        for (String category : CATEGORIES) {
            out.append(',').append(count(category, false)).append(',').append(count(category, true));
        }
        return out.toString();
    }
}
