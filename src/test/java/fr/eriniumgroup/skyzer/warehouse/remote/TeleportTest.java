package fr.eriniumgroup.skyzer.warehouse.remote;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TeleportTest {

    @Test
    void prixDUnEnvoi() {
        assertEquals(50_000, Teleport.cost(64, 64, true));
        assertEquals(200_000, Teleport.cost(64, 64, false));
        assertEquals(50_000, Teleport.cost(1, 1, true));
        assertEquals(50_000, Teleport.cost(16, 16, true));
        assertEquals(782, Teleport.cost(1, 64, true));
        assertEquals(0, Teleport.cost(0, 64, true));
    }
}
