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
 * @param odds    chances d'un tour de donner ce résultat, de 0 exclu à 1 : une recette au hasard se refait jusqu'à réussir
 * @param <K>     type d'objet
 */
public record Card<K>(String machine, List<Part<K>> inputs, List<Part<K>> outputs, double odds) {

    /** Cases de la grille, et lignes au plus pour une machine. */
    public static final int GRID = 9;
    public static final String SMART = "*";

    public record Part<K>(K key, long count) {}

    public Card {
        inputs = Collections.unmodifiableList(new ArrayList<>(inputs));
        outputs = List.copyOf(outputs);
    }

    public Card(String machine, List<Part<K>> inputs, List<Part<K>> outputs) {
        this(machine, inputs, outputs, 1);
    }

    /** Un tour peut ne rien donner. */
    public boolean random() {
        return odds < 1;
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
        return odds > 0 && odds <= 1 && (!random() || !grid()) && inputs.size() <= GRID && outputs.size() <= GRID && !outputs.isEmpty() && (!grid() || inputs.size() == GRID) && !needs().isEmpty()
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

    /** Ustensiles que la grille rend tels quels : il en faut une fois, quel que soit le nombre de tours. */
    public Map<K, Long> kept() {
        if (!grid() || outputs.size() < 2) {
            return Map.of();
        }
        Map<K, Long> back = sum(outputs.subList(1, outputs.size())), out = new LinkedHashMap<>();
        needs().forEach((k, n) -> {
            if (back.containsKey(k)) {
                out.put(k, Math.min(n, back.get(k)));
            }
        });
        return out;
    }

    /** Ce qu'un tour use vraiment. */
    public Map<K, Long> uses() {
        return less(needs(), kept());
    }

    /** De quoi faire autant de tours d'affilée. */
    public Map<K, Long> needs(long runs) {
        Map<K, Long> once = kept(), out = new LinkedHashMap<>();
        if (runs > 0) {
            needs().forEach((k, n) -> out.put(k, once.getOrDefault(k, 0L) + (n - once.getOrDefault(k, 0L)) * runs));
        }
        return out;
    }

    /** Résultats d'un tour, sans les ustensiles rendus. */
    public Map<K, Long> gives() {
        return less(sum(outputs), kept());
    }

    private static <K> Map<K, Long> less(Map<K, Long> all, Map<K, Long> kept) {
        kept.forEach((k, n) -> all.computeIfPresent(k, (x, had) -> had <= n ? null : had - n));
        return all;
    }

    /** Tours qu'il faut pour obtenir cette quantité du résultat ; en moyenne, si la recette est au hasard. */
    public long runsFor(long wanted) {
        long each = gives().get(result().key());
        return wanted <= 0 ? 0 : random() ? (long) Math.ceil(wanted / (each * odds) - 1e-9) : (wanted - 1) / each + 1;
    }

    /** Résultats que donnent ces tours ; en moyenne, si la recette est au hasard. */
    public long expected(long runs) {
        return (long) (runs * gives().get(result().key()) * odds + 1e-6);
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
