package fr.eriniumgroup.skyzer.warehouse.craft.smart;

import fr.eriniumgroup.skyzer.warehouse.craft.Card;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * Comment obtenir un objet avec ce qu'on a (S8.4) : d'abord le stock, puis le moins d'étapes, puis les ingrédients les plus
 * abondants. Règle pure : elle travaille sur des copies, donc hors du fil du serveur.
 *
 * <p>Deux temps. {@link #price} donne à chaque objet un coût en étapes, sans regarder les quantités. La recherche suit ensuite les
 * façons les moins chères et compte vraiment : elle n'essaie les autres que si le stock ne suffit pas.</p>
 */
public final class Planner<K> {

    /** Étapes d'un plan, et étapes les unes dans les autres. */
    public static final int MAX_STEPS = 64, MAX_DEPTH = 16;
    /** Essais avant de ne plus suivre que le moins cher, puis avant d'abandonner. */
    private static final int WIDE_TRIES = 2_000, MAX_TRIES = 20_000;
    /** Façons et variantes comparées quand le stock ne suffit pas. */
    private static final int WIDTH = 4;
    /** Objets regardés pour un calcul, et coût d'un objet à trouver ailleurs. */
    private static final int MAX_ITEMS = 50_000;
    private static final double MISSING = 1000, HARDER = 100;

    public enum Outcome { OK, MISSING, NO_WAY, TOO_LONG }

    public record Step<K>(Card<K> card, long runs) {}

    /**
     * @param steps   dans l'ordre où les lancer
     * @param taken   pris dans le stock
     * @param missing introuvable et infaisable
     */
    public record Plan<K>(List<Step<K>> steps, Map<K, Long> taken, Map<K, Long> missing, Outcome outcome) {}

    /** Une façon et son coût ; {@code open} : ses ingrédients encore sans coût, pendant le calcul des coûts. */
    private static final class Option<K> {
        final Way<K> way;
        final K gives;
        double cost = 1;
        int open;

        Option(Way<K> way, K gives) {
            this.way = way;
            this.gives = gives;
            this.open = way.needs().size();
            this.cost = 1 / way.odds(gives); // une recette au hasard coûte autant d'étapes que d'essais
        }
    }

    private record Priced<K>(K key, double cost) {}

    /** Une idée de plan en cours d'écriture. */
    private static final class Draft<K> {
        /** Ce qu'on avait au départ : partagé par toutes les idées, jamais modifié. */
        final Map<K, Long> stock;
        final Map<K, Long> taken, missing, spare;
        final Map<Card<K>, Long> steps;
        /** Objets en cours de fabrication dont dépend un manque : dire « il manque un bloc » pour faire ses lingots n'avance à rien. */
        final Set<K> loops;
        /** Difficulté du manque le plus dur à trouver. */
        int hard;

        Draft(Map<K, Long> stock) {
            this.stock = stock;
            taken = new LinkedHashMap<>();
            missing = new LinkedHashMap<>();
            spare = new HashMap<>();
            steps = new LinkedHashMap<>();
            loops = new HashSet<>();
        }

        Draft(Draft<K> d) {
            stock = d.stock;
            taken = new LinkedHashMap<>(d.taken);
            missing = new LinkedHashMap<>(d.missing);
            spare = new HashMap<>(d.spare);
            steps = new LinkedHashMap<>(d.steps);
            loops = new HashSet<>(d.loops);
            hard = d.hard;
        }

        long left(K k) {
            return Math.max(0, stock.getOrDefault(k, 0L)) - taken.getOrDefault(k, 0L);
        }

        /** Libre pour ce plan : le stock, et ce qu'une étape a fait en trop. */
        long has(K k) {
            return left(k) + spare.getOrDefault(k, 0L);
        }

        void use(K k, long n) {
            long made = Math.min(n, spare.getOrDefault(k, 0L));
            if (made > 0) {
                spare.merge(k, -made, Long::sum);
            }
            if (n > made) {
                taken.merge(k, n - made, Long::sum);
            }
        }

        long lacks() {
            return missing.values().stream().mapToLong(Long::longValue).sum();
        }

        /** Part restante de l'ingrédient le plus entamé : plus c'est haut, moins on vide un rack. */
        double wealth() {
            return taken.keySet().stream().mapToDouble(k -> left(k) / (double) stock.get(k)).min().orElse(1);
        }

        boolean better(Draft<K> o) {
            return loops.size() != o.loops.size() ? loops.size() < o.loops.size() : hard != o.hard ? hard < o.hard : lacks() != o.lacks() ? lacks() < o.lacks() : steps.size() != o.steps.size() ? steps.size() < o.steps.size() : wealth() > o.wealth();
        }
    }

    private final Function<K, List<Way<K>>> ways;
    private final Predicate<Way<K>> usable;
    private final Set<K> banned;
    private final ToIntFunction<K> effort;
    private final Map<K, List<Option<K>>> options = new HashMap<>();
    private int tries;
    private boolean tooLong;

    /**
     * @param ways   façons connues de faire un objet
     * @param usable vrai si l'Entrepôt a une machine pour cette façon
     * @param banned objets que le joueur interdit de prendre
     * @param effort difficulté à trouver un objet ailleurs, 0 pour le plus simple : dit quoi réclamer quand le stock ne suffit pas
     */
    public Planner(Function<K, List<Way<K>>> ways, Predicate<Way<K>> usable, Set<K> banned, ToIntFunction<K> effort) {
        this.ways = ways;
        this.usable = usable;
        this.banned = banned;
        this.effort = effort;
    }

    /** Fabrique {@code wanted} objets de plus : ceux déjà en stock ne comptent pas. */
    public Plan<K> plan(K goal, long wanted, Map<K, Long> stock) {
        tries = 0;
        tooLong = false;
        Map<K, Long> have = new HashMap<>(stock);
        banned.forEach(have::remove);
        have.remove(goal);
        price(goal, have);
        Draft<K> d = make(goal, wanted, new Draft<>(have), new HashSet<>());
        if (d == null) {
            return new Plan<>(List.of(), Map.of(), Map.of(), tooLong ? Outcome.TOO_LONG : Outcome.NO_WAY);
        }
        return new Plan<>(ordered(d.steps), d.taken, d.missing, d.missing.isEmpty() ? Outcome.OK : Outcome.MISSING);
    }

    // --- coûts ---

    /** Du moins cher au plus cher : le coût d'un objet est fixé une fois, après ceux dont il dépend. Une boucle n'en a donc pas. */
    private void price(K goal, Map<K, Long> have) {
        options.clear();
        Map<K, List<Option<K>>> usedBy = new HashMap<>();
        ArrayDeque<K> todo = new ArrayDeque<>(List.of(goal));
        Set<K> seen = new HashSet<>(todo);
        while (!todo.isEmpty()) {
            K k = todo.poll();
            List<Option<K>> of = seen.size() > MAX_ITEMS ? List.of() : ways.apply(k).stream().filter(w -> w.each(k) > 0 && usable.test(w)).map(w -> new Option<>(w, k)).toList();
            options.put(k, new ArrayList<>(of));
            for (Option<K> o : of) {
                for (Way.Need<K> n : o.way.needs()) {
                    n.any().stream().filter(x -> !banned.contains(x)).distinct().forEach(x -> {
                        usedBy.computeIfAbsent(x, y -> new ArrayList<>()).add(o);
                        if (seen.add(x)) {
                            todo.add(x);
                        }
                    });
                }
            }
        }
        Map<K, Double> cost = new HashMap<>();
        PriorityQueue<Priced<K>> queue = new PriorityQueue<>(Comparator.comparingDouble(Priced::cost));
        seen.stream().filter(k -> !k.equals(goal)).forEach(k -> {
            if (have.getOrDefault(k, 0L) > 0) {
                queue.add(new Priced<>(k, 0));
            } else if (options.get(k).isEmpty()) {
                queue.add(new Priced<>(k, missing(k)));
            }
        });
        settle(queue, cost, usedBy);
        // il ne reste que des boucles : un objet de la boucle doit venir d'ailleurs
        seen.stream().filter(k -> !k.equals(goal) && !cost.containsKey(k)).forEach(k -> queue.add(new Priced<>(k, missing(k))));
        settle(queue, cost, usedBy);
        options.values().forEach(l -> {
            l.removeIf(o -> o.open > 0);
            l.sort(Comparator.comparingDouble(o -> o.cost));
        });
    }

    private void settle(PriorityQueue<Priced<K>> queue, Map<K, Double> cost, Map<K, List<Option<K>>> usedBy) {
        while (!queue.isEmpty()) {
            Priced<K> p = queue.poll();
            if (cost.putIfAbsent(p.key(), p.cost()) != null) {
                continue;
            }
            for (Option<K> o : usedBy.getOrDefault(p.key(), List.of())) {
                for (Way.Need<K> n : o.way.needs()) {
                    // la première variante fixée est la moins chère : les suivantes ne changent rien
                    if (n.any().contains(p.key()) && n.any().stream().noneMatch(x -> !x.equals(p.key()) && cost.containsKey(x))) {
                        o.open--;
                        o.cost += p.cost();
                        if (o.open == 0) {
                            queue.add(new Priced<>(o.gives, o.cost));
                        }
                    }
                }
            }
        }
    }

    private double cost(K k) {
        List<Option<K>> l = options.getOrDefault(k, List.of());
        return l.isEmpty() ? missing(k) : l.get(0).cost;
    }

    private double missing(K k) {
        return MISSING + HARDER * effort.applyAsInt(k);
    }

    // --- recherche ---

    private int width() {
        return tries > WIDE_TRIES ? 1 : WIDTH;
    }

    /** Lance de quoi obtenir {@code n} objets ; {@code null} si aucune façon ne mène quelque part. */
    private Draft<K> make(K key, long n, Draft<K> from, Set<K> making) {
        if (making.contains(key)) {
            return null;
        }
        if (making.size() >= MAX_DEPTH || ++tries > MAX_TRIES || from.steps.size() >= MAX_STEPS) {
            tooLong = true;
            return null;
        }
        making.add(key);
        Draft<K> best = null;
        double paid = 0;
        int seen = 0;
        for (Option<K> o : options.getOrDefault(key, List.of())) {
            boolean whole = best != null && best.lacks() == from.lacks();
            if (best != null && (seen >= width() || whole && o.cost > paid)) {
                break;
            }
            Draft<K> d = run(o.way, key, n, new Draft<>(from), making);
            seen++;
            if (d != null && (best == null || d.better(best))) {
                best = d;
                paid = o.cost;
            }
        }
        making.remove(key);
        return best;
    }

    private Draft<K> run(Way<K> w, K goal, long n, Draft<K> d, Set<K> making) {
        double odds = w.odds(goal);
        long each = w.each(goal), runs = odds >= 1 ? (n - 1) / each + 1 : (long) Math.ceil(n / (each * odds) - 1e-9);
        // le même ingrédient dans plusieurs cases se choisit une fois
        Map<List<K>, Long> wants = new LinkedHashMap<>();
        w.needs().forEach(i -> wants.merge(i.any(), i.count() * (i.kept() ? 1 : runs), Long::sum));
        Map<List<K>, K> chosen = new HashMap<>();
        for (Map.Entry<List<K>, Long> e : wants.entrySet()) {
            Map.Entry<K, Draft<K>> got = obtain(e.getKey(), e.getValue(), d, making);
            if (got == null) {
                return null;
            }
            chosen.put(e.getKey(), got.getKey());
            d = got.getValue();
        }
        d.steps.merge(w.card(goal, i -> chosen.get(i.any())), runs, Long::sum);
        for (Way.Need<K> i : w.needs()) {
            if (i.kept()) {
                d.spare.merge(chosen.get(i.any()), i.count(), Long::sum); // rendu : les étapes suivantes s'en servent aussi
            }
        }
        for (Card.Part<K> p : w.outputs()) {
            d.spare.merge(p.key(), p.count() * runs, Long::sum);
        }
        d.spare.merge(goal, (odds >= 1 ? 0 : (long) (runs * each * odds + 1e-6)) - n, Long::sum); // le surplus sert aux étapes suivantes
        return d;
    }

    /** Se procure {@code n} exemplaires d'un seul de ces objets ; note ce qu'il faudra trouver ailleurs. */
    private Map.Entry<K, Draft<K>> obtain(List<K> any, long n, Draft<K> d, Set<K> making) {
        K rich = any.stream().filter(k -> !banned.contains(k) && d.has(k) >= n).max(Comparator.comparingLong(d::has)).orElse(null);
        if (rich != null) {
            d.use(rich, n);
            return Map.entry(rich, d);
        }
        List<K> open = any.stream().filter(k -> !banned.contains(k) && !making.contains(k)).sorted(Comparator.comparingDouble(this::cost)).toList();
        Draft<K> best = null;
        K pick = null;
        for (K k : open.subList(0, Math.min(open.size(), width()))) {
            Draft<K> t = new Draft<>(d);
            long got = t.has(k);
            t.use(k, got);
            Draft<K> made = make(k, n - got, t, making);
            int hard = Math.max(d.hard, effort.applyAsInt(k));
            if (made == null || made.loops.size() > t.loops.size() || made.hard > hard) {
                // rien ne le fabrique, sauf ce qu'on fait avec lui ou un objet plus rare : c'est lui qu'il faut trouver
                Set<K> back = made == null ? loops(k, making) : made.loops;
                made = t;
                made.missing.merge(k, n - got, Long::sum);
                made.hard = hard;
                back.stream().filter(x -> !x.equals(k)).forEach(made.loops::add);
            }
            if (best == null || made.better(best)) {
                best = made;
                pick = k;
            }
            if (best.lacks() == d.lacks()) {
                break;
            }
        }
        return best == null || tries > MAX_TRIES ? null : Map.entry(pick, best);
    }

    /** Ce qui, parmi les objets en cours, sert à faire celui-ci. */
    private Set<K> loops(K key, Set<K> making) {
        Set<K> out = new HashSet<>();
        options.getOrDefault(key, List.of()).forEach(o -> o.way.needs().forEach(n -> n.any().stream().filter(making::contains).forEach(out::add)));
        return out;
    }

    /** Les ingrédients avant ce qui s'en sert. */
    private static <K> List<Step<K>> ordered(Map<Card<K>, Long> steps) {
        Map<Card<K>, Long> todo = new LinkedHashMap<>(steps);
        List<Step<K>> out = new ArrayList<>();
        while (!todo.isEmpty()) {
            // deux étapes qui se nourrissent l'une l'autre : l'ordre où elles ont été trouvées
            Card<K> next = todo.keySet().stream().filter(c -> todo.keySet().stream().noneMatch(o -> o != c && feeds(o, c))).findFirst().orElseGet(() -> todo.keySet().iterator().next());
            out.add(new Step<>(next, todo.remove(next)));
        }
        return out;
    }

    private static <K> boolean feeds(Card<K> from, Card<K> to) {
        return from.outputs().stream().anyMatch(p -> to.needs().containsKey(p.key()));
    }
}
