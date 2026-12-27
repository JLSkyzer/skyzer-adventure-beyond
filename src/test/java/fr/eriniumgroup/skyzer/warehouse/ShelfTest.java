package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.warehouse.rack.CompactStorage;
import fr.eriniumgroup.skyzer.warehouse.rack.LockerStorage;
import fr.eriniumgroup.skyzer.warehouse.rack.RackStorage;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShelfTest {

    private static final List<CompactStorage.Form<String>> IRON = List.of(new CompactStorage.Form<>("pépite", 1), new CompactStorage.Form<>("lingot", 9), new CompactStorage.Form<>("bloc", 81));

    private static CompactStorage<String> compact() {
        return new CompactStorage<>(32, k -> 64, k -> IRON.stream().anyMatch(f -> f.key().equals(k)) ? IRON : List.of());
    }

    @Test
    void casierNePrendQueCeQuiNeSEmpilePas() {
        LockerStorage<String> l = new LockerStorage<>(27, k -> k.startsWith("épée") ? 1 : 64);
        assertEquals(0, l.insert("pierre", 5));
        assertEquals(20, l.insert("épée a", 20));
        assertEquals(7, l.insert("épée b", 20));
        assertEquals(0, l.insert("épée c", 1));
        l.setCases(54);
        assertEquals(27, l.insert("épée c", 40));
        assertEquals(20, l.extract("épée a", 99));
        assertEquals(34, l.used());
    }

    @Test
    void compacteurUnSeulCompte() {
        CompactStorage<String> c = compact();
        assertFalse(c.choose("sable"), "ne se compacte pas");
        assertEquals(0, c.insert("lingot", 4), "un robot ne choisit pas la matière");
        assertTrue(c.choose("lingot"));
        assertEquals(81, c.insert("pépite", 81));
        assertEquals(9, c.count("lingot"));
        assertEquals(1, c.count("bloc"));
        assertEquals(1, c.extract("lingot", 1));
        assertEquals(0, c.count("bloc"));
        assertEquals(72, c.count("pépite"));
        assertFalse(c.release(), "pas vide");
        c.extract("pépite", 72);
        assertTrue(c.holds("bloc"), "vide, il garde sa matière");
        assertTrue(c.release() && !c.holds("bloc"));
        assertEquals(0, c.insert("sable", 4));
    }

    @Test
    void uneFormePromiseEnRetireAuxAutres() {
        CompactStorage<String> c = compact();
        c.choose("bloc");
        c.insert("bloc", 1);
        assertEquals(8, c.free("lingot", Map.of("pépite", 9L)));
        assertEquals(0, c.free("bloc", Map.of("pépite", 1L)));
        assertEquals(0, c.free("pépite", Map.of("bloc", 1L)));
    }

    @Test
    void caseReserveeGardeSonObjetMemeVide() {
        RackStorage<String> r = new RackStorage<>(1, k -> 64);
        assertFalse(r.toggleLock(0), "case sans objet");
        r.insert(0, "fer", 10);
        assertTrue(r.toggleLock(0) && r.locked(0));
        r.extract("fer", 10);
        assertEquals("fer", r.key(0));
        assertTrue(r.isEmpty() && r.wants("fer") && !r.holds("fer"));
        assertEquals(3 * 64, r.insert("or", 999), "une case est réservée");
        assertEquals(5, r.copy().insert("fer", 5));
        assertTrue(r.toggleLock(0));
        assertNull(r.key(0));
    }

    @Test
    void rackVideDAbordSaCaseLaMoinsRemplie() {
        RackStorage<String> r = new RackStorage<>(1, k -> 64);
        r.set(0, "fer", 5);
        r.set(1, "fer", 64);
        r.set(3, "fer", 20);
        assertEquals(25, r.extract("fer", 25));
        assertNull(r.key(0));
        assertNull(r.key(3));
        assertEquals(64, r.count(1));
    }

    @Test
    void auHasardRienNeSePerd() {
        Random r = new Random(7);
        CompactStorage<String> c = compact();
        c.choose("pépite");
        long units = 0;
        for (int i = 0; i < 50_000; i++) {
            CompactStorage.Form<String> f = IRON.get(r.nextInt(3));
            long n = 1 + r.nextInt(3000);
            units += r.nextBoolean() ? c.insert(f.key(), n) * f.units() : -c.extract(f.key(), n) * f.units();
            assertEquals(units, c.units());
            assertTrue(units >= 0 && units <= 81L * 64 * 32);
        }
    }
}
