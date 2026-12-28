package fr.eriniumgroup.skyzer.codex.loot;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.random.RandomGenerator;

/** Choisit la collection (par poids, parmi celles où il manque un fragment à l'ouvreur) puis un fragment non lu. */
public final class FragmentPicker {

    private FragmentPicker() {}

    public static Optional<Map.Entry<String, Integer>> pick(Map<String, Integer> weights, Map<String, Integer> sizes,
                                                            Set<String> readByOpener, RandomGenerator r) {
        long total = 0;
        Map<String, Integer> usable = new TreeMap<>();
        for (Map.Entry<String, Integer> e : weights.entrySet()) {
            if (e.getValue() > 0 && sizes.getOrDefault(e.getKey(), 0) > 0) {
                usable.put(e.getKey(), e.getValue());
            }
        }
        Map<String, Integer> missing = new TreeMap<>(usable);
        missing.keySet().removeIf(id -> unread(id, sizes.get(id), readByOpener).isEmpty());
        if (!missing.isEmpty()) {
            usable = missing;
        }
        for (int weight : usable.values()) {
            total += weight;
        }
        if (total == 0) {
            return Optional.empty();
        }
        long roll = r.nextLong(total);
        String chosen = null;
        for (Map.Entry<String, Integer> e : usable.entrySet()) {
            chosen = e.getKey();
            roll -= e.getValue();
            if (roll < 0) {
                break;
            }
        }
        int size = sizes.get(chosen);
        List<Integer> unread = unread(chosen, size, readByOpener);
        int index = unread.isEmpty() ? r.nextInt(size) : unread.get(r.nextInt(unread.size()));
        return Optional.of(Map.entry(chosen, index));
    }

    private static List<Integer> unread(String collection, int size, Set<String> read) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            if (!read.contains(collection + "#" + i)) {
                out.add(i);
            }
        }
        return out;
    }
}
