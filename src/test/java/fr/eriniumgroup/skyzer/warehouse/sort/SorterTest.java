package fr.eriniumgroup.skyzer.warehouse.sort;

import fr.eriniumgroup.skyzer.warehouse.rail.Cell;
import fr.eriniumgroup.skyzer.warehouse.rail.RailMap;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SorterTest {

    /** L'objet n appartient à la famille n modulo 8. */
    private static final Sorter<Integer> SORTER = new Sorter<>(k -> Family.values()[k % 8], k -> 64);

    /** Applique une tournée comme le ferait un robot : tout prendre, puis tout poser. */
    private static void apply(List<Sorter.Slot<Integer>> slots, List<Sorter.Move<Integer>> moves) {
        for (Sorter.Move<Integer> m : moves) {
            long left = m.count();
            while (left > 0) {
                int at = -1;
                for (int i = 0; i < slots.size(); i++) {
                    Sorter.Slot<Integer> s = slots.get(i);
                    if (s.shelf() == m.from() && m.key().equals(s.key()) && s.count() > 0 && (at < 0 || s.count() < slots.get(at).count())) {
                        at = i;
                    }
                }
                Sorter.Slot<Integer> s = slots.get(at);
                long out = Math.min(left, s.count());
                left -= out;
                slots.set(at, new Sorter.Slot<>(s.shelf(), s.aisle(), s.count() == out && !s.frozen() ? null : s.key(), s.count() - out, s.stacks(), s.frozen()));
            }
        }
        for (Sorter.Move<Integer> m : moves) {
            long left = m.count();
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < slots.size() && left > 0; i++) {
                    Sorter.Slot<Integer> s = slots.get(i);
                    if (s.shelf() == m.to() && (pass == 0 ? m.key().equals(s.key()) : s.key() == null)) {
                        long in = Math.min(left, 64L * s.stacks() - s.count());
                        left -= in;
                        slots.set(i, new Sorter.Slot<>(s.shelf(), s.aisle(), m.key(), s.count() + in, s.stacks(), s.frozen()));
                    }
                }
            }
            assertEquals(0, left, "tout ce qui est pris trouve sa place");
        }
    }

    private static Map<Integer, Long> totals(List<Sorter.Slot<Integer>> slots) {
        Map<Integer, Long> m = new HashMap<>();
        slots.stream().filter(s -> s.count() > 0).forEach(s -> m.merge(s.key(), s.count(), Long::sum));
        return m;
    }

    @Test
    void deuxCentsCasesFinissentParFamille() {
        for (int seed = 0; seed < 40; seed++) {
            Random r = new Random(seed);
            List<Sorter.Slot<Integer>> slots = new ArrayList<>();
            int filled = 150 + r.nextInt(51);
            for (int i = 0; i < 200; i++) {
                slots.add(new Sorter.Slot<>(i / 4, i / 4 % 10, i < filled ? r.nextInt(60) : null, i < filled ? 1 + r.nextInt(512) : 0, 8, false));
            }
            Map<Integer, Long> before = totals(slots);
            Map<Integer, Family> current = new HashMap<>();
            int steps = 0;
            for (; ; steps++) {
                Map<Family, List<Integer>> homes = SORTER.homes(slots, current, Set.of(), f -> 0);
                current.clear();
                homes.forEach((f, list) -> list.forEach(a -> current.putIfAbsent(a, f)));
                List<Sorter.Move<Integer>> moves = SORTER.next(slots, homes);
                if (moves.isEmpty()) {
                    for (Sorter.Slot<Integer> s : slots) {
                        assertTrue(s.key() == null || homes.get(Family.values()[s.key() % 8]).contains(s.aisle()), "graine " + seed + " : " + s);
                    }
                    break;
                }
                apply(slots, moves);
                assertTrue(steps < 1000, "le tri doit finir, graine " + seed);
            }
            assertEquals(before, totals(slots), "graine " + seed);
        }
    }

    @Test
    void caseReserveeEtPleinNeBougentPas() {
        List<Sorter.Slot<Integer>> slots = new ArrayList<>(List.of(
                new Sorter.Slot<>(0, 0, 1, 512, 8, true), new Sorter.Slot<>(1, 1, 0, 512, 8, true)));
        assertEquals(List.of(), SORTER.next(slots, Map.of(Family.ORES, List.of(0), Family.BUILDING, List.of(1))));
        // une case réservée vide reçoit son objet
        slots = List.of(new Sorter.Slot<>(0, 0, 1, 0, 8, true), new Sorter.Slot<>(1, 0, 1, 5, 8, false));
        assertEquals(List.of(new Sorter.Move<>(1, 0, 1, 5L)), SORTER.next(slots, Map.of(Family.BUILDING, List.of(0))));
    }

    @Test
    void couloirChoisiParUnJoueur() {
        // un seul objet de famille 0, deux couloirs : le joueur a consacré le premier à la magie
        List<Sorter.Slot<Integer>> slots = List.of(new Sorter.Slot<>(0, 0, 0, 5, 8, false), new Sorter.Slot<>(1, 1, null, 0, 8, false));
        Map<Family, List<Integer>> homes = SORTER.homes(slots, Map.of(0, Family.MAGIC), Set.of(0), f -> 0);
        assertEquals(Map.of(Family.ORES, List.of(1)), homes);
        assertEquals(List.of(new Sorter.Move<>(0, 1, 0, 5L)), SORTER.next(slots, homes));
        // tout est choisi pour autre chose : rien ne bouge
        homes = SORTER.homes(slots, Map.of(0, Family.MAGIC, 1, Family.FOOD), Set.of(0, 1), f -> 0);
        assertEquals(List.of(), SORTER.next(slots, homes));
    }

    @Test
    void milleRacksPleinsSansAttendre() {
        Random r = new Random(3);
        List<Sorter.Slot<Integer>> slots = new ArrayList<>();
        for (int i = 0; i < 4000; i++) {
            slots.add(new Sorter.Slot<>(i / 4, i / 4 % 12, r.nextInt(3) == 0 ? 7 : r.nextInt(900), 512, 8, false));
        }
        // tout est plein : seuls des échanges restent possibles
        long best = Long.MAX_VALUE;
        for (int k = 0; k < 20; k++) {
            long t = System.nanoTime();
            assertEquals(2, SORTER.next(slots, SORTER.homes(slots, Map.of(), Set.of(), f -> 0)).size());
            best = Math.min(best, System.nanoTime() - t);
        }
        assertTrue(best < 20_000_000, best / 1e6 + " ms");
        System.out.println("tri de 1000 racks : " + best / 1e6 + " ms");
    }

    private static Set<Cell> line(int x0, int z0, int x1, int z1) {
        Set<Cell> out = new HashSet<>();
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                out.add(new Cell(x, 0, z));
            }
        }
        return out;
    }

    @Test
    void couloirsEntreDeuxIntersections() {
        Set<Cell> t = line(0, 0, 10, 0);
        t.addAll(line(5, 1, 5, 8));
        List<List<Cell>> a = Aisles.of(new RailMap(t, Map.of()), 1);
        assertEquals(3, a.size());
        assertEquals(t.size(), a.stream().mapToInt(List::size).sum());
        assertEquals(t, new HashSet<>(a.stream().flatMap(List::stream).toList()));
    }

    @Test
    void alleeDroiteCoupeeEnTravees() {
        List<List<Cell>> a = Aisles.of(new RailMap(line(0, 0, 63, 0), Map.of()), 8);
        assertEquals(8, a.size());
        assertTrue(a.stream().allMatch(l -> l.size() == 8));
        assertEquals(IntStream.range(0, 64).mapToObj(x -> new Cell(x, 0, 0)).toList(), a.stream().flatMap(List::stream).toList());
        assertEquals(1, Aisles.of(new RailMap(line(0, 0, 7, 0), Map.of()), 8).size(), "trop court pour être coupé");
    }
}
