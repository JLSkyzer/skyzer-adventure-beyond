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
}
