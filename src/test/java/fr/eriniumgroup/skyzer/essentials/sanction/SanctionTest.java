package fr.eriniumgroup.skyzer.essentials.sanction;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SanctionTest {
    private static Sanction s(long expires, boolean active) {
        return new Sanction(UUID.randomUUID(), SanctionType.MUTE, UUID.randomUUID(), "x", "staff", "raison", 0, expires, null, active);
    }

    @Test void definitifActif() { assertTrue(s(0, true).isActive(1_000_000)); }
    @Test void futurActif() { assertTrue(s(2_000_000, true).isActive(1_000_000)); }
    @Test void passeInactif() { assertFalse(s(500_000, true).isActive(1_000_000)); }
    @Test void leveeInactif() { assertFalse(s(0, false).isActive(1)); }
}
