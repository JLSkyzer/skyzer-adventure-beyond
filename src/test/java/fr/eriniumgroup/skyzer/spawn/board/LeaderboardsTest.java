package fr.eriniumgroup.skyzer.spawn.board;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LeaderboardsTest {

    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2), C = new UUID(0, 3);

    @BeforeEach
    void vider() {
        Leaderboards.clearForTests();
    }

    private static List<LeaderboardEntry> trois() {
        return List.of(new LeaderboardEntry(A, "a", 30), new LeaderboardEntry(B, "b", 20), new LeaderboardEntry(C, "c", 10));
    }

    @Test
    void cachesExclus() {
        Leaderboards.register("x", (s, n) -> trois().stream().limit(n).toList());
        List<LeaderboardEntry> r = Leaderboards.topVisible(null, "x", 2, id -> id.equals(A));
        assertEquals(List.of("b", "c"), r.stream().map(LeaderboardEntry::name).toList());
    }

    @Test
    void idInconnuVide() {
        assertTrue(Leaderboards.topVisible(null, "absent", 5, id -> false).isEmpty());
    }

    @Test
    void ordreDesIds() {
        Leaderboards.register("z", (s, n) -> List.of());
        Leaderboards.register("a", (s, n) -> List.of());
        assertEquals(List.of("z", "a"), Leaderboards.ids());
    }

    @Test
    void formatParDefautNumber() {
        Leaderboards.register("n", (s, n) -> List.of());
        assertEquals(Leaderboards.ValueFormat.NUMBER, Leaderboards.format("n"));
        assertEquals(Leaderboards.ValueFormat.NUMBER, Leaderboards.format("inconnu"));
    }

    @Test
    void dateRendueCommeDate() {
        Leaderboards.register("guardian_seve", (s, n) -> List.of(), Leaderboards.ValueFormat.DATE);
        assertEquals(Leaderboards.ValueFormat.DATE, Leaderboards.format("guardian_seve"));
        assertEquals("2025-12-09", Leaderboards.valueText(Leaderboards.ValueFormat.DATE, 1_765_238_400_000L, ZoneOffset.UTC));
    }

    @Test
    void margeSiTousLesPremiersSontCaches() {
        Leaderboards.register("m", (s, n) -> trois().stream().limit(n).toList());
        List<LeaderboardEntry> r = Leaderboards.topVisible(null, "m", 1, id -> !id.equals(C));
        assertEquals(List.of("c"), r.stream().map(LeaderboardEntry::name).toList());
        assertEquals(Set.of(), Set.of());
    }
}
