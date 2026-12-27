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

/** Les rails d'un Entrepôt : cases voisines reliées, chemin le plus rapide. Un Garage est une case au bout de son rail. */
public final class RailMap {

    /** Secondes pour une case à pleine vitesse, et pour un virage : freiner, s'arrêter, pivoter, repartir. */
    private static final double STEP = 1 / 3.0, TURN = 1.4;

    private final Set<Cell> cells;
    /** Garage → seule case par laquelle on y entre. */
    private final Map<Cell, Cell> docks;

    public RailMap(Set<Cell> cells, Map<Cell, Cell> docks) {
        this.cells = new HashSet<>(cells);
        this.docks = Map.copyOf(docks);
        this.cells.addAll(docks.keySet());
    }

    public Set<Cell> cells() {
        return Collections.unmodifiableSet(cells);
    }

    public boolean has(Cell c) {
        return cells.contains(c);
    }

    public boolean isDock(Cell c) {
        return docks.containsKey(c);
    }

    public List<Cell> neighbours(Cell c) {
        List<Cell> out = new ArrayList<>(4);
        for (int d = 0; d < 4; d++) {
            Cell n = c.step(d);
            if (cells.contains(n) && linked(c, n)) {
                out.add(n);
            }
        }
        return out;
    }

    private boolean linked(Cell a, Cell b) {
        return (!docks.containsKey(a) || docks.get(a).equals(b)) && (!docks.containsKey(b) || docks.get(b).equals(a));
    }

    /** Durée de roulage d'un chemin, en secondes : sert à comparer et à annoncer une attente. */
    public static double seconds(List<Cell> path) {
        double t = 0;
        int dir = -1;
        for (int i = 1; i < path.size(); i++) {
            int d = path.get(i - 1).dirTo(path.get(i));
            t += STEP + (dir >= 0 && d != dir ? TURN : 0);
            dir = d;
        }
        return t;
    }

    private record State(Cell cell, int dir) {}

    private record Visit(State state, double cost) {}

    /** Durée de roulage depuis {@code from} jusqu'à chaque case atteignable, en secondes. */
    public Map<Cell, Double> secondsFrom(Cell from) {
        Map<Cell, Double> out = new HashMap<>();
        if (!cells.contains(from)) {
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
                int d = v.state().cell().dirTo(n);
                State next = new State(n, d);
                double cost = v.cost() + STEP + (v.state().dir() >= 0 && v.state().dir() != d ? TURN : 0);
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
        if (!cells.contains(from) || !cells.contains(to)) {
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
                int d = s.cell().dirTo(n);
                State next = new State(n, d);
                double cost = v.cost() + STEP + (s.dir() >= 0 && s.dir() != d ? TURN : 0);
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
