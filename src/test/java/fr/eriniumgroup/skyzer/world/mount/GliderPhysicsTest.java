package fr.eriniumgroup.skyzer.world.mount;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GliderPhysicsTest {

    @Test
    void laChutePlafonneAuTauxDeDescente() {
        assertEquals(-0.06, GliderPhysics.nextVerticalSpeed(-0.05, 0.08, 0.06), 1e-9);
        assertEquals(0.52, GliderPhysics.nextVerticalSpeed(0.6, 0.08, 0.06), 1e-9);
    }

    @Test
    void uneDescenteTropDouceEstRelevee() {
        // sous 0,03125 le serveur vanilla expulserait le pilote
        assertEquals(-GliderPhysics.MIN_SINK, GliderPhysics.verticalSpeed(0, 0, 0.5, 0.001), 1e-9);
    }

    @Test
    void regarderVersLeBasFaitPlonger() {
        assertTrue(GliderPhysics.verticalSpeed(0, 60, 0.5, 0.06) < -0.4);
    }

    @Test
    void impulsionSelonLaChargeEtBornee() {
        assertEquals(0.4, GliderPhysics.flapImpulse(-5), 1e-9);
        assertEquals(1.0, GliderPhysics.flapImpulse(500), 1e-9);
    }

    @Test
    void unPlaneDeCinquanteBlocsPorteLoin() {
        double d = GliderPhysics.glideDistance(50, 0.5, GliderPhysics.GRAVITY, 0.06);
        assertTrue(d > 400 && d < 430, "distance " + d);
    }
}
