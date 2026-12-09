package fr.eriniumgroup.skyzer.core.progress;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ActProviderTest {
    @AfterEach void reset() { ActProvider.setSource(null); }

    @Test void parDefautActeUn() { assertEquals(1, ActProvider.currentAct(null, UUID.randomUUID())); }

    @Test void sourceBornee() {
        UUID u = UUID.randomUUID();
        ActProvider.setSource((s, p) -> 7);
        assertEquals(3, ActProvider.currentAct(null, u));
        ActProvider.setSource((s, p) -> 0);
        assertEquals(1, ActProvider.currentAct(null, u));
        ActProvider.setSource((s, p) -> null);
        assertEquals(1, ActProvider.currentAct(null, u));
        ActProvider.setSource((s, p) -> 2);
        assertEquals(2, ActProvider.currentAct(null, u));
    }
}
