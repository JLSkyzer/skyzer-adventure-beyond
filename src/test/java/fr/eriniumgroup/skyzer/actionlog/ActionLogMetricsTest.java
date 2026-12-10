package fr.eriniumgroup.skyzer.actionlog;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ActionLogMetricsTest {

    @Test void moyenneGlissante() {
        ActionLogMetrics m = new ActionLogMetrics();
        for (long nanos : new long[]{200_000L, 400_000L}) {
            for (int i = 0; i < 1200; i++) {
                m.add(nanos);
                m.endTick();
            }
        }
        assertEquals(0.4, m.avgMsPerTick(), 1e-9);
        assertEquals(0.4, m.maxMsPerTick(), 1e-9);
        assertEquals(2400, m.events());
    }
}
