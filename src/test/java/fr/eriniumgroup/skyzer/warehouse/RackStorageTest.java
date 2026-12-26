package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.warehouse.rack.RackStorage;
import fr.eriniumgroup.skyzer.warehouse.rack.RackTier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RackStorageTest {

    private static RackStorage<String> rack(RackTier t) {
        return new RackStorage<>(t.stacks(), k -> k.equals("epee") ? 1 : k.equals("oeuf") ? 16 : 64);
    }

    @Test
    void quatreTypesEtPasUnDePlus() {
        RackStorage<String> r = rack(RackTier.BASE);
        for (String k : new String[] {"fer", "or", "bois", "pomme"}) {
            assertEquals(10, r.insert(k, 10));
        }
        assertEquals(0, r.insert("cinquieme", 10));
        assertEquals(5, r.insert("fer", 5));
        assertEquals(15, r.count("fer"));
    }

    @Test
    void capaciteEnPiles() {
        RackStorage<String> r = rack(RackTier.BASE);
        assertEquals(2048, r.insert("fer", 1_000_000));
        assertEquals(8, rack(RackTier.BASE).insert(0, "epee", 100));
        assertEquals(128, rack(RackTier.BASE).insert(0, "oeuf", 1000));
        assertEquals(393_216, rack(RackTier.FUSION).insert("fer", Long.MAX_VALUE));
    }

    @Test
    void paliersDoublesAuDessusDeLEmeraude() {
        RackTier[] t = RackTier.values();
        for (int i = RackTier.EMERALD.ordinal() + 1; i < t.length; i++) {
            assertEquals(2 * t[i - 1].stacks(), t[i].stacks());
        }
    }

    @Test
    void ameliorerNePerdRien() {
        RackStorage<String> r = rack(RackTier.BASE);
        r.insert("fer", 2048);
        r.setStacksPerSlot(RackTier.COPPER.stacks());
        assertEquals(2048, r.count("fer"));
        assertEquals(2048, r.insert("fer", 5000));
    }

    @Test
    void sortirVideLaCase() {
        RackStorage<String> r = rack(RackTier.BASE);
        r.insert("fer", 10);
        assertEquals(10, r.extract("fer", 64));
        assertNull(r.key(0));
        assertTrue(r.isEmpty());
    }

    @Test
    void repriseAuDelaDeLaCapacite() {
        RackStorage<String> r = rack(RackTier.BASE);
        r.insert("fer", 2048);
        assertEquals(0, r.forceInsert("fer", 100));
        assertEquals(2148, r.count("fer"));
        assertEquals(7, r.forceInsert("or", 7), "aucune case : à rendre ailleurs");
    }
}
