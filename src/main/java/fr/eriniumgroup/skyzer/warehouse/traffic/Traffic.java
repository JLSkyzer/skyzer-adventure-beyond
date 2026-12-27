package fr.eriniumgroup.skyzer.warehouse.traffic;

import fr.eriniumgroup.skyzer.warehouse.rail.Cell;
import fr.eriniumgroup.skyzer.warehouse.rail.RailMap;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * La circulation d'un Entrepôt. Deux règles suffisent pour que personne ne reste figé :
 * <ul>
 * <li>un robot ne roule que si tout son chemin est libre, et il le tient jusqu'au bout ;</li>
 * <li>il ne part que si, une fois arrivé, tous les robots peuvent encore rentrer chez eux, l'un après l'autre.</li>
 * </ul>
 * La seconde (l'algorithme du banquier) garantit qu'un robot au moins peut toujours bouger. Celui qui attend depuis trop
 * longtemps reçoit la priorité : ceux qui le gênent se rangent, au pire dans leur Garage, jusqu'à ce qu'il passe.
 */
public final class Traffic {

    /** Attente avant de recevoir la priorité, en ticks : la plupart des attentes finissent seules. */
    public static final int PATIENCE = 40;
    /** Sans aucun départ depuis ce temps alors qu'un robot attend, la seconde règle est levée : des rails ont été cassés. */
    public static final int STUCK = 200;

    private static final class Bot {
        final Cell home;
        /** Où il est, ou où il s'arrêtera s'il roule. */
        Cell stop;
        /** Où il veut aller, s'il attend. */
        Cell goal;
        long since;

        Bot(Cell home, Cell stop) {
            this.home = home;
            this.stop = stop;
        }

        boolean out() {
            return !stop.equals(home);
        }
    }

    private final Map<UUID, Bot> bots = new LinkedHashMap<>();
    private final Map<Cell, UUID> held = new HashMap<>();
    private UUID first;
    private Set<Cell> firstPath = Set.of();
    /** Rentrés pour laisser passer le prioritaire : ils ne ressortent pas avant lui. */
    private final Set<UUID> parked = new HashSet<>();
    private long lastStart;
    private int forced;

    /** Un robot immobile entre dans la circulation, ou change de Garage. */
    public void put(UUID id, Cell home, Cell at) {
        drop(id);
        bots.put(id, new Bot(home, at));
        held.putIfAbsent(at, id);
    }

    public void drop(UUID id) {
        bots.remove(id);
        held.values().removeIf(id::equals);
        if (id.equals(first)) {
            unpromise();
        }
    }

    public UUID holder(Cell c) {
        return held.get(c);
    }

    /** Départs accordés malgré la seconde règle : zéro tant que personne ne casse les rails. */
    public int forced() {
        return forced;
    }

    /** Le robot roule et ne tient plus que ces cases. */
    public void hold(UUID id, Collection<Cell> cells) {
        held.values().removeIf(id::equals);
        cells.forEach(c -> held.putIfAbsent(c, id));
    }

    /** Le robot n'attend plus rien. */
    public void content(UUID id) {
        Bot b = bots.get(id);
        if (b != null) {
            b.goal = null;
        }
        if (id.equals(first)) {
            unpromise();
        }
    }

    private void unpromise() {
        first = null;
        firstPath = Set.of();
        parked.clear();
    }

    private boolean taken(Cell c, UUID by) {
        UUID h = held.get(c);
        return h != null && !h.equals(by);
    }

    /** Chemin accordé à un robot immobile, tenu aussitôt, détour compris ; vide : il attend. */
    public List<Cell> ask(RailMap rails, UUID id, Cell to, long now) {
        Bot b = bots.get(id);
        boolean home = to.equals(b.home), yields = first != null && !id.equals(first) && !home;
        List<Cell> path = yields && parked.contains(id) ? List.of() : rails.path(b.stop, to, c -> taken(c, id) || yields && firstPath.contains(c));
        if (!path.isEmpty() && !home) {
            Map<UUID, Cell> after = new HashMap<>(Map.of(id, to));
            boolean safe = safe(rails, after);
            if (safe && yields) {
                after.put(first, bots.get(first).goal);
                safe = safe(rails, after);
            }
            if (!safe && now - Math.max(lastStart, b.goal == null ? now : b.since) >= STUCK) {
                forced++;
                safe = true;
            }
            if (!safe) {
                path = List.of();
            }
        }
        if (path.isEmpty()) {
            if (b.goal == null) {
                b.since = now;
            }
            b.goal = to;
            return path;
        }
        content(id);
        start(id, b, path, now);
        return path;
    }

    private void start(UUID id, Bot b, List<Cell> path, long now) {
        hold(id, path);
        b.stop = path.get(path.size() - 1);
        lastStart = now;
    }

    /**
     * Tous les robots peuvent-ils rentrer l'un après l'autre, une fois ceux-ci arrivés là ? Ceux qui ne le peuvent déjà plus,
     * parce qu'un rail a été cassé, ne comptent pas : ils n'arrêtent pas les autres.
     */
    private boolean safe(RailMap rails, Map<UUID, Cell> moved) {
        Set<UUID> stuck = stuck(rails, moved);
        return stuck.isEmpty() || stuck(rails, Map.of()).containsAll(stuck);
    }

    private Set<UUID> stuck(RailMap rails, Map<UUID, Cell> moved) {
        Map<Cell, UUID> out = new HashMap<>();
        for (var e : bots.entrySet()) {
            Cell at = moved.getOrDefault(e.getKey(), e.getValue().stop);
            if (!at.equals(e.getValue().home)) {
                out.put(at, e.getKey());
            }
        }
        boolean again = true;
        while (again && !out.isEmpty()) {
            again = false;
            for (Cell at : new ArrayList<>(out.keySet())) {
                Cell home = bots.get(out.get(at)).home;
                if (nearest(rails, at, c -> !c.equals(at) && out.containsKey(c), home::equals) != null) {
                    out.remove(at);
                    again = true;
                }
            }
        }
        return new HashSet<>(out.values());
    }

    /** Case acceptée la plus proche, sans passer par une case fermée ; {@code null} s'il n'y en a pas. */
    private static Cell nearest(RailMap rails, Cell from, Predicate<Cell> closed, Predicate<Cell> wanted) {
        ArrayDeque<Cell> todo = new ArrayDeque<>(List.of(from));
        Set<Cell> seen = new HashSet<>(todo);
        while (!todo.isEmpty()) {
            Cell c = todo.poll();
            if (wanted.test(c)) {
                return c;
            }
            for (Cell n : rails.neighbours(c)) {
                if (!closed.test(n) && seen.add(n)) {
                    todo.add(n);
                }
            }
        }
        return null;
    }

    /**
     * Fait de la place à celui qui attend depuis le plus longtemps : rend les chemins des robots à ranger, déjà tenus. À appeler
     * quelques fois par seconde.
     *
     * @param free robots immobiles et sans travail en cours, le moins gênant à déranger d'abord
     */
    public Map<UUID, List<Cell>> untangle(RailMap rails, List<UUID> free, long now) {
        if (first == null) {
            bots.entrySet().stream().filter(e -> e.getValue().goal != null && now - e.getValue().since >= PATIENCE)
                    .min(java.util.Comparator.comparingLong(e -> e.getValue().since)).ifPresent(e -> first = e.getKey());
        }
        if (first == null) {
            return Map.of();
        }
        Bot w = bots.get(first);
        firstPath = new HashSet<>(rails.path(w.stop, w.goal));
        if (firstPath.isEmpty()) {
            content(first); // plus aucun rail n'y mène : ce n'est pas un embouteillage
            return Map.of();
        }
        List<UUID> inWay = firstPath.stream().map(held::get).filter(h -> h != null && !h.equals(first)).distinct().toList();
        // d'abord un pas de côté, pour ceux qui sont sur le chemin
        for (UUID id : free) {
            if (inWay.contains(id)) {
                Bot b = bots.get(id);
                Cell to = nearest(rails, b.stop, c -> taken(c, id) || rails.red(c), c -> !firstPath.contains(c) && (!rails.isDock(c) || c.equals(b.home))
                        && safe(rails, Map.of(id, c)) && safe(rails, Map.of(id, c, first, w.goal)));
                if (to != null) {
                    return move(rails, id, b, to, now);
                }
            }
        }
        if (inWay.stream().anyMatch(h -> !free.contains(h))) {
            return Map.of(); // il roule ou il travaille : la voie se libérera seule
        }
        // sinon chacun rentre, le premier qui le peut : la seconde règle dit qu'il y en a toujours un
        List<UUID> order = new ArrayList<>(inWay);
        free.stream().filter(id -> !order.contains(id) && !id.equals(first)).forEach(order::add);
        if (free.contains(first)) {
            order.add(first);
        }
        for (UUID id : order) {
            Bot b = bots.get(id);
            if (b.out() && nearest(rails, b.stop, c -> taken(c, id) || rails.red(c), b.home::equals) != null) {
                parked.add(id);
                return move(rails, id, b, b.home, now);
            }
        }
        return Map.of();
    }

    private Map<UUID, List<Cell>> move(RailMap rails, UUID id, Bot b, Cell to, long now) {
        List<Cell> path = rails.path(b.stop, to, c -> taken(c, id));
        start(id, b, path, now);
        return Map.of(id, path);
    }
}
