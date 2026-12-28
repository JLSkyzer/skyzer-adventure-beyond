package fr.eriniumgroup.skyzer.warehouse.panel;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlowTest {

    private static final long T = 20_000 * Flow.DAY + 5 * Flow.HOUR;

    @Test
    void septJoursGlissants() {
        Flow<String> f = new Flow<>(T);
        f.add("fer", 100, T);
        f.add("fer", -30, T);
        f.add("fer", 5, T + 3 * Flow.DAY);
        assertEquals(105, f.in("fer"));
        assertEquals(30, f.out("fer"));
        f.add("or", 1, T + 6 * Flow.DAY);
        assertEquals(105, f.in("fer"), "le premier jour compte encore");
        f.add("or", 1, T + 7 * Flow.DAY);
        assertEquals(5, f.in("fer"), "le premier jour est sorti");
        assertEquals(0, f.out("fer"));
        f.add("or", 1, T + 40 * Flow.DAY);
        assertEquals(java.util.Set.of("or"), f.keys(), "plus rien depuis longtemps");
    }

    @Test
    void ceQuiVaManquer() {
        Flow<String> f = new Flow<>(T);
        f.add("pain", -10, T + 1000);
        assertEquals(10 * Flow.HOUR, f.left("pain", 100, T + 1000).orElseThrow(), "au moins une heure d'observation");
        f.add("pain", -10, T + 2 * Flow.HOUR);
        assertEquals(10 * Flow.HOUR, f.left("pain", 100, T + 2 * Flow.HOUR).orElseThrow());
        f.add("pain", 20, T + 2 * Flow.HOUR);
        assertTrue(f.left("pain", 100, T + 2 * Flow.HOUR).isEmpty(), "il ne baisse pas");
        assertTrue(f.left("inconnu", 5, T).isEmpty());
        assertEquals(0, vide(f).left("sel", 0, T + 3 * Flow.HOUR).orElseThrow());
    }

    private static Flow<String> vide(Flow<String> f) {
        f.add("sel", -4, T + 3 * Flow.HOUR);
        return f;
    }

    @Test
    void placeComptee() {
        Flow<Integer> f = new Flow<>(T);
        for (int i = 0; i < Flow.MAX + 50; i++) {
            f.add(i, i == 0 ? 1000 : 1, T);
        }
        assertEquals(Flow.MAX, f.keys().size());
        assertEquals(1000, f.in(0), "le plus mouvementé reste");
    }
}
