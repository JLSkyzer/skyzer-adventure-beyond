package fr.eriniumgroup.skyzer.messenger.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FlightMathTest {

    static final Waypoint O = new Waypoint("minecraft:overworld", 0, 64, 0);
    static final Waypoint X800 = new Waypoint("minecraft:overworld", 800, 64, 0);
    static final Waypoint X3000 = new Waypoint("minecraft:overworld", 3000, 64, 0);

    @Test
    void dureeEgaleDistanceSurVitesse() {
        assertEquals(2000, FlightMath.legTicks(800, 8, 6000, 0));
    }

    @Test
    void dureePlafonnee() {
        assertEquals(6000, FlightMath.legTicks(3000, 8, 6000, 0));
    }

    @Test
    void supplementInterDimensionApresLePlafond() {
        assertEquals(7200, FlightMath.legTicks(3000, 8, 6000, 1200));
    }

    @Test
    void dureeMinimaleUneSeconde() {
        assertEquals(20, FlightMath.legTicks(0.5, 8, 6000, 0));
    }

    @Test
    void distanceMemeDimension() {
        assertEquals(3000.0, FlightMath.distance(O, 1, X3000, 1), 1e-9);
    }

    @Test
    void distanceMemeDimensionEnTroisDimensions() {
        Waypoint haut = new Waypoint("minecraft:overworld", 0, 64 + 4, 3);
        assertEquals(5.0, FlightMath.distance(O, 1, haut, 1), 1e-9);
    }

    @Test
    void distanceDepuisLeNether() {
        Waypoint n = new Waypoint("minecraft:the_nether", 100, 64, 0);
        assertEquals(800.0, FlightMath.distance(n, 8, O, 1), 1e-9);
    }

    @Test
    void positionAMiChemin() {
        Leg l = new Leg(LegKind.OUTBOUND, O, X800, 1, 1, 1000, 2000, 800);
        assertEquals(new Waypoint("minecraft:overworld", 400, 64, 0), FlightMath.position(l, 2000));
        assertEquals(O, FlightMath.position(l, 500));
        assertEquals(X800, FlightMath.position(l, 9999));
        assertEquals(500, FlightMath.progressPermille(l, 2000));
        assertEquals(400.0, FlightMath.remainingDistance(l, 2000), 1e-9);
        assertEquals(1000, FlightMath.remainingTicks(l, 2000));
    }

    @Test
    void positionInterDimension() {
        Waypoint n = new Waypoint("minecraft:the_nether", 100, 64, 0);
        Leg l = new Leg(LegKind.OUTBOUND, n, O, 8, 1, 0, 1000, 800);
        assertTrue(l.interDim());
        Waypoint q1 = FlightMath.position(l, 250);
        assertEquals("minecraft:the_nether", q1.dim());
        assertEquals(75.0, q1.x(), 1e-9);
        Waypoint q3 = FlightMath.position(l, 750);
        assertEquals("minecraft:overworld", q3.dim());
        assertEquals(200.0, q3.x(), 1e-9);
    }

    @Test
    void interDimensionGardeLAltitudeDeChaqueDimension() {
        // Terminal du Nether à y=63, Comptoir de l'Overworld à y=-60 : l'altitude de l'un n'a aucun sens chez l'autre.
        // Interpolée, elle faisait plonger le Messager sous le sol dès le départ et l'éclat se jouait dans la roche.
        Waypoint n = new Waypoint("minecraft:the_nether", 0, 63, 52);
        Waypoint c = new Waypoint("minecraft:overworld", 0, -60, 403);
        Leg l = new Leg(LegKind.OUTBOUND, n, c, 8, 1, 0, 1000, 13);
        assertEquals(63.0, FlightMath.position(l, 100).y(), 1e-9);
        assertEquals(63.0, FlightMath.position(l, 499).y(), 1e-9);
        assertEquals(-60.0, FlightMath.position(l, 501).y(), 1e-9);
        assertEquals(-60.0, FlightMath.position(l, 900).y(), 1e-9);
    }

    @Test
    void distanceEtTempsRestantsDecroissentStrictement() {
        Leg l = new Leg(LegKind.OUTBOUND, O, X800, 1, 1, 1000, 2000, 800);
        double prevDist = Double.MAX_VALUE;
        long prevTicks = Long.MAX_VALUE;
        for (long now = 1000; now <= 2900; now += 100) {
            double d = FlightMath.remainingDistance(l, now);
            long t = FlightMath.remainingTicks(l, now);
            assertTrue(d < prevDist, "distance à " + now);
            assertTrue(t < prevTicks, "ticks à " + now);
            prevDist = d;
            prevTicks = t;
        }
        assertEquals(0.0, FlightMath.remainingDistance(l, 3000), 1e-9);
        assertEquals(0, FlightMath.remainingTicks(l, 3000));
        assertEquals(0, FlightMath.remainingTicks(l, 5000));
    }

    @Test
    void legFinitALEndTick() {
        Leg l = new Leg(LegKind.RETURN, O, X800, 1, 1, 1000, 2000, 800);
        assertEquals(3000, l.endTick());
    }

    @Test
    void fraisDePort() {
        assertEquals(400, FlightMath.shippingFee(3000, 100, 10, 0));
        assertEquals(900, FlightMath.shippingFee(3000, 100, 10, 500));
        assertEquals(105, FlightMath.shippingFee(55, 100, 10, 0));
    }
}
