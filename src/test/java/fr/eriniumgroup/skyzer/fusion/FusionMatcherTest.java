package fr.eriniumgroup.skyzer.fusion;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FusionMatcherTest {

    private record Stack(String id, int count) {
    }

    private static Optional<int[][]> match(List<Stack> slots, String ids, int... counts) {
        List<Predicate<Stack>> required = java.util.Arrays.stream(ids.split(","))
                .<Predicate<Stack>>map(id -> s -> s.id().equals(id)).toList();
        return FusionMatcher.match(slots, Stack::count, required, counts);
    }

    @Test
    void preleveJusteCeQuIlFaut() {
        int[][] plan = match(List.of(new Stack("a", 3), new Stack("b", 1)), "a,b", 2, 1).orElseThrow();
        assertArrayEquals(new int[]{0, 2}, plan[0]);
        assertArrayEquals(new int[]{1, 1}, plan[1]);
    }

    @Test
    void cumuleDeuxCases() {
        assertTrue(match(List.of(new Stack("a", 1), new Stack("a", 1)), "a", 2).isPresent());
        assertTrue(match(List.of(new Stack("a", 1)), "a", 2).isEmpty());
    }

    @Test
    void uneUniteNeSertQuUneFois() {
        assertTrue(match(List.of(new Stack("a", 1), new Stack("b", 1)), "a,a", 1, 1).isEmpty());
    }
}
