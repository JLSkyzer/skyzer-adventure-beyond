package fr.eriniumgroup.skyzer.fusion;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FusionProcessTest {

    private static FusionProcess process(long mana, long energy, int rpm, int time) {
        return new FusionProcess(new FusionProcess.Requirement(mana, energy, rpm, time));
    }

    @Test
    void consommeExactementLeTotal() {
        FusionProcess p = process(1000, 3000, 32, 7);
        long mana = 0, energy = 0;
        FusionProcess.TickResult r = null;
        for (int i = 0; i < 7; i++) {
            r = p.tick(1_000_000, 1_000_000, 64, false, true);
            mana += p.manaToConsume();
            energy += p.energyToConsume();
        }
        assertEquals(FusionProcess.TickResult.DONE, r);
        assertEquals(1000, mana);
        assertEquals(3000, energy);
    }

    @Test
    void pauseSansPerteQuandUneEntreeManque() {
        FusionProcess p = process(100, 100, 0, 10);
        p.tick(100, 100, 0, false, true);
        assertEquals(FusionProcess.TickResult.STALLED_MANA, p.tick(0, 100, 0, false, true));
        assertEquals(0, p.manaToConsume());
        assertEquals(FusionProcess.TickResult.STALLED_ENERGY, p.tick(100, 0, 0, false, true));
        assertEquals(1, p.progress());
    }

    @Test
    void rotationInsuffisante() {
        FusionProcess p = process(10, 10, 32, 5);
        assertEquals(FusionProcess.TickResult.STALLED_ROTATION, p.tick(100, 100, 31, false, true));
        assertEquals(FusionProcess.TickResult.STALLED_ROTATION, p.tick(100, 100, 64, true, true));
        assertEquals(FusionProcess.TickResult.PROGRESSED, p.tick(100, 100, -32, false, true));
    }

    @Test
    void sortiePleine() {
        FusionProcess p = process(10, 10, 0, 2);
        assertEquals(FusionProcess.TickResult.PROGRESSED, p.tick(100, 100, 0, false, false));
        assertEquals(FusionProcess.TickResult.STALLED_OUTPUT, p.tick(100, 100, 0, false, false));
        assertEquals(0, p.energyToConsume());
        assertEquals(FusionProcess.TickResult.DONE, p.tick(100, 100, 0, false, true));
    }
}
