package fr.eriniumgroup.skyzer.essentials.rtp;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RtpSearchTest {
    @Test void toujoursDansLAnneau() {
        RandomSource r = RandomSource.create(42);
        for (int i = 0; i < 10_000; i++) {
            BlockPos p = RtpSearch.candidate(r, 0, 0, 500, 5000);
            long d2 = (long) p.getX() * p.getX() + (long) p.getZ() * p.getZ();
            assertTrue(d2 >= 500L * 500 - 1500 && d2 <= 5000L * 5000 + 15000, "hors anneau : " + p);
        }
    }

    @Test void anneauDegenere() {
        RandomSource r = RandomSource.create(7);
        for (int i = 0; i < 1000; i++) {
            BlockPos p = RtpSearch.candidate(r, 0, 0, 1000, 1000);
            double d = Math.sqrt((double) p.getX() * p.getX() + (double) p.getZ() * p.getZ());
            assertEquals(1000, d, 1.5);
        }
    }

    @Test void estDansLAnneau() {
        assertTrue(RtpSearch.isInRing(600, 0, 500, 5000));
        assertFalse(RtpSearch.isInRing(100, 100, 500, 5000));
        assertFalse(RtpSearch.isInRing(6000, 0, 500, 5000));
    }
}
