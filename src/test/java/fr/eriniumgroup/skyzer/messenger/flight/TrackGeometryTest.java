package fr.eriniumgroup.skyzer.messenger.flight;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TrackGeometryTest {

    static final String OW = "minecraft:overworld";
    static final String NETHER = "minecraft:the_nether";

    static Leg leg(Waypoint a, Waypoint b, double sa, double sb) {
        return new Leg(LegKind.OUTBOUND, a, b, sa, sb, 0, 1000, 1000);
    }

    @Test
    void procheDuSegmentDansLaBonneDimension() {
        Leg l = leg(new Waypoint(OW, 0, 64, 0), new Waypoint(OW, 1000, 64, 0), 1, 1);
        assertTrue(TrackGeometry.near(l, OW, 500, 64, 100, 160));
    }

    @Test
    void auDelaDuRayonOuAuDelaDesExtremites() {
        Leg l = leg(new Waypoint(OW, 0, 64, 0), new Waypoint(OW, 1000, 64, 0), 1, 1);
        assertFalse(TrackGeometry.near(l, OW, 500, 64, 1000, 160));
        assertFalse(TrackGeometry.near(l, OW, -500, 64, 0, 160)); // derrière le départ : la distance se mesure au point de départ
        assertTrue(TrackGeometry.near(l, OW, -100, 64, 0, 160));
    }

    @Test
    void autreDimensionJamais() {
        Leg l = leg(new Waypoint(OW, 0, 64, 0), new Waypoint(OW, 1000, 64, 0), 1, 1);
        assertFalse(TrackGeometry.near(l, NETHER, 500, 64, 0, 160));
    }

    @Test
    void interDimensionDeuxMoitiesDansDeuxDimensions() {
        // Overworld (0,0) vers Nether (0,0) : échelles 1 et 8 ; arrivée ramenée à l'échelle du départ = (0,0).
        Leg l = leg(new Waypoint(OW, 800, 64, 0), new Waypoint(NETHER, 0, 64, 0), 1, 8);
        // moitié départ : de (800,0) à (400,0) dans l'Overworld
        assertTrue(TrackGeometry.near(l, OW, 600, 64, 0, 50));
        assertFalse(TrackGeometry.near(l, OW, 100, 64, 0, 50));
        // moitié arrivée : départ ramené à l'échelle du Nether = (100,0), de (50,0) à (0,0) dans le Nether
        assertTrue(TrackGeometry.near(l, NETHER, 25, 64, 0, 20));
        assertFalse(TrackGeometry.near(l, NETHER, 600, 64, 0, 20));
    }

    @Test
    void interDimensionSuitLAltitudeDeLaDimensionDuJoueur() {
        Leg l = leg(new Waypoint(NETHER, 0, 64, 0), new Waypoint(OW, 800, -60, 0), 8, 1);
        assertTrue(TrackGeometry.near(l, NETHER, 40, 64, 0, 20));
        assertTrue(TrackGeometry.near(l, OW, 600, -60, 0, 20));
        assertFalse(TrackGeometry.near(l, OW, 600, 64, 0, 20));
    }
}
