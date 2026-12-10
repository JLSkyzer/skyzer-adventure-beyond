package fr.eriniumgroup.skyzer.world.guardian;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ParticipationTest {

    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2), C = new UUID(0, 3);

    @Test
    void tiersSousLeSeuilNEstPasParticipant() {
        Participation p = new Participation();
        p.recordDamage(A, 600);
        p.recordDamage(B, 380);
        p.recordDamage(C, 19.9);
        assertEquals(Set.of(A, B), p.participants(1000, 0.02));
    }

    @Test
    void degatsCumules() {
        Participation p = new Participation();
        p.recordDamage(A, 10);
        p.recordDamage(A, 10);
        assertEquals(Set.of(A), p.participants(1000, 0.02));
    }
}
