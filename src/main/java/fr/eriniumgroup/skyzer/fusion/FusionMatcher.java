package fr.eriniumgroup.skyzer.fusion;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/** Correspondance d'une recette avec des cases, sans ordre : quoi prélever, et dans quelle case. */
public final class FusionMatcher {

    private FusionMatcher() {}

    /**
     * @return une liste de {@code {case, quantité}} à prélever, ou vide s'il manque quelque chose. Les entrées sont
     * servies dans l'ordre ; les ingrédients d'une même recette ne doivent pas se recouvrir.
     */
    public static <S> Optional<int[][]> match(List<S> slots, ToIntFunction<S> count, List<Predicate<S>> required,
                                              int[] requiredCounts) {
        int[] left = new int[slots.size()];
        for (int i = 0; i < left.length; i++) {
            left[i] = count.applyAsInt(slots.get(i));
        }
        List<int[]> plan = new ArrayList<>();
        for (int r = 0; r < required.size(); r++) {
            int need = requiredCounts[r];
            for (int i = 0; i < left.length && need > 0; i++) {
                if (left[i] > 0 && required.get(r).test(slots.get(i))) {
                    int take = Math.min(need, left[i]);
                    left[i] -= take;
                    need -= take;
                    plan.add(new int[]{i, take});
                }
            }
            if (need > 0) {
                return Optional.empty();
            }
        }
        return Optional.of(plan.toArray(new int[0][]));
    }
}
