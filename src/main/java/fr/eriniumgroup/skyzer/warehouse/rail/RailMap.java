package fr.eriniumgroup.skyzer.warehouse.rail;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Les rails d'un Entrepôt : cases reliées, étages compris, chemin le plus rapide. Un Garage est une case au bout de son rail.
 */
public final class RailMap {

    /**
     * Forme d'une case de rail. Les directions sont celles de {@link Cell} ; -1 : aucune.
     *
     * @param up   direction vers laquelle elle monte d'un bloc
     * @param lift monte-charge : relié aussi à celui du dessus et du dessous
     * @param axis seul axe où l'on y roule, 0 nord-sud ou 1 est-ouest
     * @param way  seul sens où l'on y roule
     * @param red  feu au rouge à la pose ; il change ensuite sans refaire le plan, voir {@link #signal}
     * @param door porte automatique
     */
    public record Shape(int up, boolean lift, int axis, int way, boolean red, boolean door) {

        public static final Shape FLAT = new Shape(-1, false, -1, -1, false, false), LIFT = new Shape(-1, true, -1, -1, false, false);

        public static Shape slope(int up) {
            return new Shape(up, false, up % 2, -1, false, false);
        }

        public static Shape oneWay(int way) {
            return new Shape(-1, false, way % 2, way, false, false);
        }

        public static Shape signal(int axis, boolean red) {
            return new Shape(-1, false, axis, -1, red, false);
        }

        public static Shape door(int axis) {
            return new Shape(-1, false, axis, -1, false, true);
        }

        boolean opens(int dir) {
            return axis < 0 || dir % 2 == axis;
        }

        /** Hauteur du sol au bord de la case, de ce côté. */
        int edge(int dir) {
            return dir == up ? 1 : 0;
        }

        /** Le robot peut-il s'y arrêter pour servir un bloc ? */
        public boolean serves() {
            return up < 0 && !lift && !door;
        }
    }

    /** Secondes pour une case à pleine vitesse, pour un étage de monte-charge, et pour un virage : freiner, s'arrêter, pivoter, repartir. */
    private static final double STEP = 1 / 3.0, LIFT = 0.5, TURN = 1.4;
    /** Direction d'un trajet vertical. */
    private static final int VERTICAL = 4;

    private final Map<Cell, Shape> cells;
    /** Garage → seule case par laquelle on y entre. */
    private final Map<Cell, Cell> docks;
    private final Map<Cell, List<Cell>> links = new HashMap<>();
    private final Set<Cell> red = new HashSet<>();

    public RailMap(Map<Cell, Shape> cells, Map<Cell, Cell> docks) {
        this.cells = new HashMap<>(cells);
        this.docks = Map.copyOf(docks);
        docks.keySet().forEach(c -> this.cells.put(c, Shape.FLAT));
        this.cells.forEach((c, s) -> signal(c, s.red()));
    }

    /** Rails plats seulement. */
    public RailMap(Set<Cell> flat, Map<Cell, Cell> docks) {
        this(flat.stream().collect(java.util.stream.Collectors.toMap(c -> c, c -> Shape.FLAT)), docks);
    }

    public Set<Cell> cells() {
        return Collections.unmodifiableSet(cells.keySet());
    }

    public boolean has(Cell c) {
        return cells.containsKey(c);
    }

    /** Un feu change de couleur. */
    public void signal(Cell c, boolean stop) {
        if (stop) {
            red.add(c);
        } else {
            red.remove(c);
        }
    }

    public boolean red(Cell c) {
        return red.contains(c);
    }

    public Shape shape(Cell c) {
        return cells.getOrDefault(c, Shape.FLAT);
    }

    public boolean isDock(Cell c) {
        return docks.containsKey(c);
    }

    public boolean serves(Cell c) {
        return has(c) && !isDock(c) && shape(c).serves();
    }

    /** Hauteur du sol au centre de la case. */
    public double floor(Cell c) {
        return c.y() + (shape(c).up() >= 0 ? 0.5 : 0);
    }

    /** Deux cases se touchent-elles par un bord à la même hauteur ? Ne dit rien du sens de circulation. */
    public static boolean meets(Cell a, Shape sa, Cell b, Shape sb) {
        int d = a.dirTo(b);
        if (d < 0) {
            return sa.lift() && sb.lift() && a.x() == b.x() && a.z() == b.z() && Math.abs(a.y() - b.y()) == 1;
        }
        int back = (d + 2) % 4;
        return sa.opens(d) && sb.opens(back) && a.y() + sa.edge(d) == b.y() + sb.edge(back);
    }

    /** Cases où l'on peut aller depuis celle-ci, sens uniques respectés, feux ignorés. */
    public List<Cell> neighbours(Cell c) {
        return links.computeIfAbsent(c, k -> {
            List<Cell> out = new ArrayList<>(4);
            for (int d = 0; d < 4; d++) {
                for (int dy = -1; dy <= 1; dy++) {
                    add(out, c, c.step(d).up(dy), d);
                }
            }
            add(out, c, c.up(1), VERTICAL);
            add(out, c, c.up(-1), VERTICAL);
            return List.copyOf(out);
        });
    }

    private void add(List<Cell> out, Cell a, Cell b, int d) {
        Shape sa = cells.get(a), sb = cells.get(b);
        if (sa == null || sb == null || !meets(a, sa, b, sb)) {
            return;
        }
        boolean door = (!docks.containsKey(a) || docks.get(a).equals(b)) && (!docks.containsKey(b) || docks.get(b).equals(a));
        boolean way = (sa.way() < 0 || sa.way() == d) && (sb.way() < 0 || sb.way() == d);
        if (door && way) {
            out.add(b);
        }
    }

    /** Ce chemin existe-t-il toujours, case après case ? */
    public boolean whole(List<Cell> path) {
        for (int i = 0; i < path.size(); i++) {
            if (!has(path.get(i)) || i > 0 && !neighbours(path.get(i - 1)).contains(path.get(i))) {
                return false;
            }
        }
        return true;
    }

    /** Cases où un robot de ce Garage peut aller et d'où il peut revenir : un sens unique mal placé en retire. */
    public Set<Cell> roundTrip(Cell garage) {
        Map<Cell, List<Cell>> into = new HashMap<>();
        cells.keySet().forEach(c -> neighbours(c).forEach(n -> into.computeIfAbsent(n, k -> new ArrayList<>()).add(c)));
        Set<Cell> out = spread(garage, this::neighbours);
        out.retainAll(spread(garage, c -> into.getOrDefault(c, List.of())));
        return out;
    }

    private static Set<Cell> spread(Cell from, Function<Cell, List<Cell>> next) {
        Set<Cell> seen = new HashSet<>(Set.of(from));
        ArrayDeque<Cell> todo = new ArrayDeque<>(seen);
        while (!todo.isEmpty()) {
            for (Cell n : next.apply(todo.poll())) {
                if (seen.add(n)) {
                    todo.add(n);
                }
            }
        }
        return seen;
    }

    private static int dir(Cell a, Cell b) {
        int d = a.dirTo(b);
        return d < 0 ? VERTICAL : d;
    }

    private static double cost(int before, int d) {
        return (d == VERTICAL ? LIFT : STEP) + (before >= 0 && before != d ? TURN : 0);
    }

    /** Durée de roulage d'un chemin, en secondes : sert à comparer et à annoncer une attente. */
    public static double seconds(List<Cell> path) {
        double t = 0;
        int dir = -1;
        for (int i = 1; i < path.size(); i++) {
            int d = dir(path.get(i - 1), path.get(i));
            t += cost(dir, d);
            dir = d;
        }
        return t;
    }

    private record State(Cell cell, int dir) {}

    private record Visit(State state, double cost) {}

    /** Durée de roulage depuis {@code from} jusqu'à chaque case atteignable, en secondes. Les feux ne comptent pas. */
    public Map<Cell, Double> secondsFrom(Cell from) {
        Map<Cell, Double> out = new HashMap<>();
        if (!has(from)) {
            return out;
        }
        Map<State, Double> best = new HashMap<>();
        PriorityQueue<Visit> queue = new PriorityQueue<>(java.util.Comparator.comparingDouble(Visit::cost));
        queue.add(new Visit(new State(from, -1), 0));
        while (!queue.isEmpty()) {
            Visit v = queue.poll();
            if (v.cost() > best.getOrDefault(v.state(), 0.0)) {
                continue;
            }
            out.putIfAbsent(v.state().cell(), v.cost());
            for (Cell n : neighbours(v.state().cell())) {
                int d = dir(v.state().cell(), n);
                State next = new State(n, d);
                double cost = v.cost() + cost(v.state().dir(), d);
                if (cost < best.getOrDefault(next, Double.MAX_VALUE)) {
                    best.put(next, cost);
                    queue.add(new Visit(next, cost));
                }
            }
        }
        return out;
    }

    /** Chemin le plus rapide, les deux bouts compris ; vide s'il n'y en a pas. */
    public List<Cell> path(Cell from, Cell to) {
        return path(from, to, c -> false);
    }

    /** Même chose, sans entrer dans les cases fermées ni passer un feu rouge ; {@code from} peut en être une. */
    public List<Cell> path(Cell from, Cell to, Predicate<Cell> closed) {
        if (!has(from) || !has(to)) {
            return List.of();
        }
        if (from.equals(to)) {
            return List.of(from);
        }
        Map<State, Double> best = new HashMap<>();
        Map<State, State> back = new HashMap<>();
        PriorityQueue<Visit> queue = new PriorityQueue<>(java.util.Comparator.comparingDouble(Visit::cost));
        queue.add(new Visit(new State(from, -1), 0));
        while (!queue.isEmpty()) {
            Visit v = queue.poll();
            State s = v.state();
            if (v.cost() > best.getOrDefault(s, 0.0)) {
                continue;
            }
            if (s.cell().equals(to)) {
                ArrayDeque<Cell> out = new ArrayDeque<>();
                for (State b = s; b != null; b = back.get(b)) {
                    out.addFirst(b.cell());
                }
                return List.copyOf(out);
            }
            for (Cell n : neighbours(s.cell())) {
                if (red(n) || closed.test(n)) {
                    continue;
                }
                int d = dir(s.cell(), n);
                State next = new State(n, d);
                double cost = v.cost() + cost(s.dir(), d);
                if (cost < best.getOrDefault(next, Double.MAX_VALUE)) {
                    best.put(next, cost);
                    back.put(next, s);
                    queue.add(new Visit(next, cost));
                }
            }
        }
        return List.of();
    }
}
