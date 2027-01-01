package fr.eriniumgroup.skyzer.chronicles;

import fr.eriniumgroup.skyzer.chronicles.model.DependencyGraph;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DependencyGraphTest {
    @Test
    void cycleSimpleDetecte() {
        assertEquals(List.of(List.of("a", "b")), DependencyGraph.cycles(Map.of("a", List.of("b"), "b", List.of("a"))));
    }

    @Test
    void sansCycle() {
        assertTrue(DependencyGraph.cycles(Map.of("a", List.of(), "b", List.of("a"))).isEmpty());
    }

    @Test void uneTresLongueSuiteNeDebordePas() {
        java.util.Map<String, java.util.List<String>> edges = new java.util.LinkedHashMap<>();
        for (int i = 0; i < 100_000; i++) {
            edges.put("q" + i, java.util.List.of("q" + (i + 1)));
        }
        edges.put("q100000", java.util.List.of());
        assertTrue(DependencyGraph.cycles(edges).isEmpty());
        edges.put("q100000", java.util.List.of("q0"));
        assertEquals(1, DependencyGraph.cycles(edges).size());
    }
}
