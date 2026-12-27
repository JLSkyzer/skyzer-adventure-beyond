package fr.eriniumgroup.skyzer.warehouse.craft;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ce que dit une carte de recette : quoi mettre, dans quelle machine, et ce qui doit en sortir. Règle pure.
 *
 * @param machine identifiant du bloc qui fait le travail ; vide pour la grille 3 × 3 de la Station ; {@link #SMART} quand la
 *                carte ne donne que l'objet voulu, et que l'Entrepôt cherche le reste
 * @param inputs  pour la grille, exactement neuf cases, vides comprises ({@code null}) ; pour une machine, une ligne par objet
 * @param outputs ce qui sort d'un tour ; le premier est le résultat voulu
 * @param <K>     type d'objet
 */
public record Card<K>(String machine, List<Part<K>> inputs, List<Part<K>> outputs) {

    /** Cases de la grille, et lignes au plus pour une machine. */
    public static final int GRID = 9;
    public static final String SMART = "*";

    public record Part<K>(K key, long count) {}

    public Card {
        inputs = Collections.unmodifiableList(new ArrayList<>(inputs));
        outputs = List.copyOf(outputs);
    }

    public boolean grid() {
        return machine.isEmpty();
    }

    public boolean smart() {
        return machine.equals(SMART);
    }

    /** Une carte sans ingrédient, sans résultat ou aux quantités folles ne se lance pas. */
    public boolean valid(long maxCount) {
        if (smart()) {
            return inputs.isEmpty() && outputs.size() == 1 && outputs.get(0).count() == 1;
        }
        return inputs.size() <= GRID && outputs.size() <= GRID && !outputs.isEmpty() && (!grid() || inputs.size() == GRID) && !needs().isEmpty()
                && inputs.stream().allMatch(p -> p == null ? grid() : p.count() > 0 && p.count() <= (grid() ? 1 : maxCount))
                && outputs.stream().allMatch(p -> p.count() > 0 && p.count() <= maxCount);
    }

    public Part<K> result() {
        return outputs.get(0);
    }

    /** Ingrédients d'un tour. */
    public Map<K, Long> needs() {
        return sum(inputs);
    }

    /** Résultats d'un tour. */
    public Map<K, Long> gives() {
        return sum(outputs);
    }

    /** Tours qu'il faut pour obtenir cette quantité du résultat. */
    public long runsFor(long wanted) {
        long each = gives().get(result().key());
        return wanted <= 0 ? 0 : (wanted - 1) / each + 1;
    }

    private static <K> Map<K, Long> sum(List<Part<K>> parts) {
        Map<K, Long> m = new LinkedHashMap<>();
        parts.forEach(p -> {
            if (p != null) {
                m.merge(p.key(), p.count(), Long::sum);
            }
        });
        return m;
    }
}
