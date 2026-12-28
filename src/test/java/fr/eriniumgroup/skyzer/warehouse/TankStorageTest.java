package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.warehouse.rack.RackStorage;
import fr.eriniumgroup.skyzer.warehouse.rack.RackTier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** La Cuve : la même réserve qu'un rack, comptée en millièmes de seau, et fermée aux objets. */
class TankStorageTest {

    private static final int PILE = 4000;

    private static RackStorage<String> tank(RackTier t) {
        return new RackStorage<>(t.stacks(), k -> k.startsWith("fluide") ? PILE : 0);
    }

    @Test
    void quatreFluidesEtPasUnDePlus() {
        RackStorage<String> t = tank(RackTier.BASE);
        for (int i = 1; i <= 4; i++) {
            assertEquals(1000, t.insert("fluide" + i, 1000));
        }
        assertEquals(0, t.insert("fluide5", 1000));
        assertEquals(250, t.insert("fluide1", 250));
        assertEquals(1250, t.count("fluide1"));
    }

    @Test
    void capaciteExacteParCase() {
        for (RackTier r : RackTier.values()) {
            assertEquals((long) r.stacks() * PILE, tank(r).insert(0, "fluide1", Long.MAX_VALUE));
        }
    }

    @Test
    void aucunObjetNEntre() {
        assertEquals(0, tank(RackTier.BASE).insert("fer", 64));
        assertEquals(0, tank(RackTier.BASE).insert(0, "fer", 64));
    }
}
