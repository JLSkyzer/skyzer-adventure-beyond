package fr.eriniumgroup.skyzer.messenger.flight;

/**
 * Une jambe de vol, datée en ticks de jeu.
 *
 * @param fromScale échelle de coordonnées de la dimension de départ ({@code DimensionType.coordinateScale()})
 * @param toScale   échelle de la dimension d'arrivée
 * @param distance  distance simulée (voir {@link FlightMath#distance})
 */
public record Leg(LegKind kind, Waypoint from, Waypoint to, double fromScale, double toScale,
                  long startTick, long durationTicks, double distance) {

    public boolean interDim() {
        return !from.dim().equals(to.dim());
    }

    public long endTick() {
        return startTick + durationTicks;
    }
}
