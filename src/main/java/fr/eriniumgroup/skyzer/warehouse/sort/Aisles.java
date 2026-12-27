package fr.eriniumgroup.skyzer.warehouse.sort;

import fr.eriniumgroup.skyzer.warehouse.rail.Cell;
import fr.eriniumgroup.skyzer.warehouse.rail.RailMap;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Couloirs d'un Entrepôt : les portions de rail entre deux intersections. S'il y en a trop peu, les plus longs sont coupés en
 * travées, pour qu'une allée toute droite se range aussi par familles. Même plan de rails, mêmes couloirs.
 */
public final class Aisles {

    /** En dessous, une travée ne se coupe plus. */
    private static final int SHORTEST = 6;
    private static final Comparator<Cell> ORDER = Comparator.comparingInt(Cell::y).thenComparingInt(Cell::x).thenComparingInt(Cell::z);

    private Aisles() {}

    /** @param wanted nombre de couloirs souhaité */
    public static List<List<Cell>> of(RailMap rails, int wanted) {
        Map<Cell, Set<Cell>> around = new HashMap<>();
        for (Cell c : rails.cells()) {
            for (Cell n : rails.neighbours(c)) {
                if (!rails.isDock(c) && !rails.isDock(n)) {
                    around.computeIfAbsent(c, k -> new HashSet<>()).add(n);
                    around.computeIfAbsent(n, k -> new HashSet<>()).add(c);
                }
            }
        }
        List<Cell> cells = rails.cells().stream().filter(c -> !rails.isDock(c)).sorted(ORDER).toList();
        Set<Cell> seen = new HashSet<>();
        List<List<Cell>> out = new ArrayList<>();
        // d'abord depuis les bouts, pour lire chaque couloir dans l'ordre où on le parcourt ; puis ce qui reste, les boucles
        for (boolean ends : new boolean[] {true, false}) {
            for (Cell c : cells) {
                if (!seen.contains(c) && !crossing(around, c) && (!ends || straight(around, c).size() < 2)) {
                    out.add(walk(around, c, seen));
                }
            }
        }
        // une intersection va avec le premier couloir qui la touche
        for (Cell c : cells) {
            if (seen.add(c)) {
                List<Cell> near = out.stream().filter(a -> around.get(c).contains(a.get(0)) || around.get(c).contains(a.get(a.size() - 1))).findFirst().orElse(null);
                if (near == null) {
                    out.add(new ArrayList<>(List.of(c)));
                } else if (around.get(c).contains(near.get(near.size() - 1))) {
                    near.add(c);
                } else {
                    near.add(0, c);
                }
            }
        }
        while (out.size() < wanted) {
            List<Cell> longest = out.stream().max(Comparator.comparingInt(List::size)).orElse(List.of());
            if (longest.size() < 2 * SHORTEST) {
                break;
            }
            int at = out.indexOf(longest), half = longest.size() / 2;
            out.set(at, new ArrayList<>(longest.subList(0, half)));
            out.add(at + 1, new ArrayList<>(longest.subList(half, longest.size())));
        }
        return out;
    }

    private static boolean crossing(Map<Cell, Set<Cell>> around, Cell c) {
        return around.getOrDefault(c, Set.of()).size() > 2;
    }

    private static List<Cell> straight(Map<Cell, Set<Cell>> around, Cell c) {
        return around.getOrDefault(c, Set.of()).stream().filter(n -> !crossing(around, n)).sorted(ORDER).toList();
    }

    private static List<Cell> walk(Map<Cell, Set<Cell>> around, Cell from, Set<Cell> seen) {
        List<Cell> out = new ArrayList<>();
        ArrayDeque<Cell> todo = new ArrayDeque<>(List.of(from));
        while (!todo.isEmpty()) {
            Cell c = todo.poll();
            if (seen.add(c)) {
                out.add(c);
                straight(around, c).stream().filter(n -> !seen.contains(n)).findFirst().ifPresent(todo::add);
            }
        }
        return out;
    }
}
