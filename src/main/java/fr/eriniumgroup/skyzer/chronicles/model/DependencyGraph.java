package fr.eriniumgroup.skyzer.chronicles.model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Recherche des cycles de dépendances (composantes fortement connexes, algorithme de Tarjan). */
public final class DependencyGraph {

    private final Map<String, List<String>> edges;
    private final Map<String, Integer> index = new HashMap<>();
    private final Map<String, Integer> low = new HashMap<>();
    private final Deque<String> stack = new ArrayDeque<>();
    private final Set<String> onStack = new HashSet<>();
    private final List<List<String>> cycles = new ArrayList<>();
    private int counter;

    private DependencyGraph(Map<String, List<String>> edges) {
        this.edges = edges;
    }

    /** Chaque cycle (ids triés) ; les arêtes vers un nœud absent sont ignorées. */
    public static List<List<String>> cycles(Map<String, List<String>> edges) {
        DependencyGraph g = new DependencyGraph(new TreeMap<>(edges));
        for (String node : g.edges.keySet()) {
            if (!g.index.containsKey(node)) {
                g.visit(node);
            }
        }
        g.cycles.sort(Comparator.comparing(c -> c.get(0)));
        return g.cycles;
    }

    private void visit(String v) {
        index.put(v, counter);
        low.put(v, counter);
        counter++;
        stack.push(v);
        onStack.add(v);
        boolean self = false;
        for (String w : edges.getOrDefault(v, List.of())) {
            if (!edges.containsKey(w)) {
                continue;
            }
            self |= w.equals(v);
            if (!index.containsKey(w)) {
                visit(w);
                low.put(v, Math.min(low.get(v), low.get(w)));
            } else if (onStack.contains(w)) {
                low.put(v, Math.min(low.get(v), index.get(w)));
            }
        }
        if (low.get(v).equals(index.get(v))) {
            List<String> component = new ArrayList<>();
            String w;
            do {
                w = stack.pop();
                onStack.remove(w);
                component.add(w);
            } while (!w.equals(v));
            if (component.size() > 1 || self) {
                Collections.sort(component);
                cycles.add(component);
            }
        }
    }
}
