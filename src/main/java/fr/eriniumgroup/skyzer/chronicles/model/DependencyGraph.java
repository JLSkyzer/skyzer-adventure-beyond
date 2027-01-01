package fr.eriniumgroup.skyzer.chronicles.model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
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

    /** Une quête en cours de visite et la prochaine de ses dépendances à suivre. */
    private record Step(String node, Iterator<String> next) {}

    private void open(Deque<Step> path, String v) {
        index.put(v, counter);
        low.put(v, counter);
        counter++;
        stack.push(v);
        onStack.add(v);
        path.push(new Step(v, edges.getOrDefault(v, List.of()).iterator()));
    }

    /** Sans appel récursif : une suite de dix mille quêtes ne déborde pas la pile. */
    private void visit(String start) {
        Deque<Step> path = new ArrayDeque<>();
        open(path, start);
        while (!path.isEmpty()) {
            String v = path.peek().node();
            if (path.peek().next().hasNext()) {
                String w = path.peek().next().next();
                if (!edges.containsKey(w)) {
                    continue;
                }
                if (!index.containsKey(w)) {
                    open(path, w);
                } else if (onStack.contains(w)) {
                    low.put(v, Math.min(low.get(v), index.get(w)));
                }
                continue;
            }
            path.pop();
            if (!path.isEmpty()) {
                low.merge(path.peek().node(), low.get(v), Math::min);
            }
            if (low.get(v).equals(index.get(v))) {
                close(v);
            }
        }
    }

    private void close(String v) {
        List<String> component = new ArrayList<>();
        String w;
        do {
            w = stack.pop();
            onStack.remove(w);
            component.add(w);
        } while (!w.equals(v));
        if (component.size() > 1 || edges.getOrDefault(v, List.of()).contains(v)) {
            Collections.sort(component);
            cycles.add(component);
        }
    }
}
