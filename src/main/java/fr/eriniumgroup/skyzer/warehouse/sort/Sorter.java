package fr.eriniumgroup.skyzer.warehouse.sort;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.function.ToLongFunction;

/**
 * Range un Entrepôt, un déplacement à la fois. Règle pure.
 *
 * <p>Chaque déplacement vide une case, ou en met une dans le bon couloir sans en sortir une autre du sien : le tri finit
 * toujours, puis ne propose plus rien.
 */
public final class Sorter<K> {

    /**
     * Une case d'un rack.
     *
     * @param aisle  couloir du rack, numéroté du plus proche au plus loin du Hub
     * @param key    ce qu'elle contient ou ce à quoi elle est réservée ; {@code null} : libre
     * @param stacks piles qu'elle contient au plus
     * @param frozen réservée, promise ou déplacée depuis peu : elle peut recevoir le même objet, rien de plus
     */
    public record Slot<K>(int shelf, int aisle, K key, long count, int stacks, boolean frozen) {}

    /** À faire en une seule tournée : tout prendre, puis tout poser. */
    public record Move<K>(int from, int to, K key, long count) {}

    private final Function<K, Family> family;
    private final ToIntFunction<K> maxStack;

    public Sorter(Function<K, Family> family, ToIntFunction<K> maxStack) {
        this.family = family;
        this.maxStack = maxStack;
    }

    /**
     * Donne ses couloirs à chaque famille : elle garde ceux qu'elle a, prend le plus proche s'il lui en manque, et partage
     * quand il n'y en a plus de libre.
     *
     * @param current couloir → famille déjà choisie, par le tri ou par un joueur
     * @param fixed   couloirs dont un joueur a choisi la famille : aucune autre n'y va
     * @param demand  ce que les joueurs demandent le plus se rapproche du Hub
     */
    public Map<Family, List<Integer>> homes(List<Slot<K>> slots, Map<Integer, Family> current, Set<Integer> fixed, ToLongFunction<Family> demand) {
        Map<Integer, Integer> room = new java.util.TreeMap<>();
        Map<Family, Integer> need = new EnumMap<>(Family.class);
        for (Slot<K> s : slots) {
            room.merge(s.aisle(), 1, Integer::sum);
            if (s.key() != null) {
                need.merge(family.apply(s.key()), 1, Integer::sum);
            }
        }
        List<Family> order = need.keySet().stream().sorted(Comparator.comparingLong(demand).thenComparingInt(need::get).reversed().thenComparing(f -> f)).toList();
        Map<Family, List<Integer>> out = new EnumMap<>(Family.class);
        List<Integer> free = new ArrayList<>(room.keySet());
        for (Family f : order) {
            List<Integer> own = new ArrayList<>(room.keySet().stream().filter(a -> current.get(a) == f).toList());
            free.removeAll(own);
            out.put(f, own);
        }
        free.removeAll(fixed);
        // d'abord un couloir chacune, puis ce qui manque aux plus grandes
        for (boolean first : new boolean[] {true, false}) {
            for (Family f : order) {
                List<Integer> own = out.get(f);
                while (!free.isEmpty() && (first ? own.isEmpty() : own.stream().mapToInt(room::get).sum() < need.get(f))) {
                    own.add(free.remove(0));
                }
            }
        }
        Map<Integer, Integer> spare = new java.util.TreeMap<>(room);
        for (Family f : order) {
            int left = need.get(f);
            for (int a : out.get(f)) {
                int into = Math.min(left, spare.get(a));
                spare.merge(a, -into, Integer::sum);
                left -= into;
            }
            need.put(f, left);
        }
        spare.keySet().removeAll(fixed);
        for (Family f : order) {
            for (int left = need.get(f); left > 0 && !spare.isEmpty(); ) {
                int a = spare.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
                if (spare.get(a) <= 0) {
                    break;
                }
                int into = Math.min(left, spare.get(a));
                out.get(f).add(a);
                spare.merge(a, -into, Integer::sum);
                left -= into;
            }
        }
        return out;
    }

    /** Prochaine tournée ; vide : tout est à sa place, ou rien ne peut bouger. */
    public List<Move<K>> next(List<Slot<K>> slots, Map<Family, List<Integer>> homes) {
        Map<K, List<Slot<K>>> byKey = new java.util.LinkedHashMap<>();
        Map<Integer, List<Slot<K>>> emptyIn = new HashMap<>();
        for (Slot<K> s : slots) {
            if (s.key() != null) {
                byKey.computeIfAbsent(s.key(), k -> new ArrayList<>()).add(s);
            } else if (!s.frozen()) {
                emptyIn.computeIfAbsent(s.aisle(), k -> new ArrayList<>()).add(s);
            }
        }
        List<Slot<K>> wrong = new ArrayList<>();
        for (List<Slot<K>> same : byKey.values()) {
            List<Slot<K>> movable = movable(same);
            // une case pleine ne reçoit rien : elle n'est même pas regardée
            List<Slot<K>> open = same.stream().filter(o -> (o.count() > 0 || o.frozen()) && o.count() < room(o, o.key())).toList();
            for (Slot<K> s : movable) {
                Move<K> m = merge(s, open, homes);
                if (m != null) {
                    return List.of(m);
                }
                if (!home(s.key(), s.aisle(), homes)) {
                    wrong.add(s);
                }
            }
        }
        for (Slot<K> s : wrong) {
            for (int a : homes.getOrDefault(family.apply(s.key()), List.of())) {
                for (Slot<K> e : emptyIn.getOrDefault(a, List.of())) {
                    if (fits(s, e)) {
                        return List.of(new Move<>(s.shelf(), e.shelf(), s.key(), s.count()));
                    }
                }
            }
        }
        Map<Integer, List<Slot<K>>> wrongIn = new HashMap<>();
        wrong.forEach(s -> wrongIn.computeIfAbsent(s.aisle(), k -> new ArrayList<>()).add(s));
        for (Slot<K> s : wrong) {
            for (int a : homes.getOrDefault(family.apply(s.key()), List.of())) {
                for (Slot<K> o : wrongIn.getOrDefault(a, List.of())) {
                    if (o.shelf() != s.shelf() && !o.key().equals(s.key()) && fits(s, o) && fits(o, s)) {
                        return List.of(new Move<>(s.shelf(), o.shelf(), s.key(), s.count()), new Move<>(o.shelf(), s.shelf(), o.key(), o.count()));
                    }
                }
            }
        }
        return List.of();
    }

    /**
     * Cases d'un même objet qu'on peut vider. Un robot prend dans un rack, pas dans une case : seule la plus petite de chaque
     * rack se vide à coup sûr.
     */
    private static <K> List<Slot<K>> movable(List<Slot<K>> same) {
        Map<Integer, Slot<K>> least = new java.util.LinkedHashMap<>();
        Set<Integer> held = new java.util.HashSet<>();
        for (Slot<K> s : same) {
            least.merge(s.shelf(), s, (a, b) -> b.count() < a.count() ? b : a);
            if (s.frozen()) {
                held.add(s.shelf());
            }
        }
        return least.values().stream().filter(s -> s.count() > 0 && !held.contains(s.shelf())).toList();
    }

    private boolean fits(Slot<K> what, Slot<K> into) {
        return what.count() <= room(into, what.key());
    }

    private long room(Slot<K> s, K key) {
        return (long) s.stacks() * maxStack.applyAsInt(key);
    }

    private boolean home(K key, int aisle, Map<Family, List<Integer>> homes) {
        return homes.getOrDefault(family.apply(key), List.of()).contains(aisle);
    }

    /** Vide cette case dans une autre du même objet : celle du bon couloir d'abord, puis la plus remplie. */
    private Move<K> merge(Slot<K> s, List<Slot<K>> same, Map<Family, List<Integer>> homes) {
        Slot<K> to = same.stream().filter(o -> o.shelf() != s.shelf() && o.count() + s.count() <= room(o, o.key()))
                .max(Comparator.comparing((Slot<K> o) -> home(o.key(), o.aisle(), homes)).thenComparingLong(Slot::count)).orElse(null);
        return to == null ? null : new Move<>(s.shelf(), to.shelf(), s.key(), s.count());
    }
}
