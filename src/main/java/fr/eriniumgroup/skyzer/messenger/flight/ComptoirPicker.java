package fr.eriniumgroup.skyzer.messenger.flight;

import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;
import java.util.function.ToDoubleFunction;

/** Choix du Comptoir d'un vol : la même dimension d'abord (le plus proche), sinon le plus proche ailleurs. */
public final class ComptoirPicker {

    private ComptoirPicker() {}

    public static Optional<Waypoint> nearest(Waypoint from, double fromScale, Collection<Waypoint> comptoirs,
                                             ToDoubleFunction<String> scaleOf) {
        Comparator<Waypoint> stable = Comparator.comparing(Waypoint::dim)
                .thenComparingDouble(Waypoint::x).thenComparingDouble(Waypoint::y).thenComparingDouble(Waypoint::z);
        Optional<Waypoint> same = comptoirs.stream()
                .filter(c -> c.dim().equals(from.dim()))
                .min(Comparator.comparingDouble((Waypoint c) -> FlightMath.distance(from, fromScale, c, fromScale))
                        .thenComparing(stable));
        if (same.isPresent()) return same;
        return comptoirs.stream()
                .min(Comparator.comparingDouble(
                        (Waypoint c) -> FlightMath.distance(from, fromScale, c, scaleOf.applyAsDouble(c.dim())))
                        .thenComparing(stable));
    }
}
