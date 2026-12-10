package fr.eriniumgroup.skyzer.exchange.common;

import java.util.OptionalLong;

/** Calculs monétaires des échanges, en centimes. Tout débordement ou valeur nulle ou négative est refusé. */
public final class ExchangeMath {

    private ExchangeMath() {}

    /** {@code unités × prix unitaire}, vide si un des deux est nul ou négatif, ou en cas de débordement. */
    public static OptionalLong total(long units, long unitPriceCents) {
        if (units <= 0 || unitPriceCents <= 0 || units > Long.MAX_VALUE / unitPriceCents) {
            return OptionalLong.empty();
        }
        return OptionalLong.of(units * unitPriceCents);
    }

    /** Somme bloquée à la création d'un ordre d'achat. */
    public static OptionalLong orderLock(int quantity, long unitPriceCents) {
        return total(quantity, unitPriceCents);
    }

    /** Somme à rendre : {@code restant × prix}, jamais plus que ce qui est bloqué. */
    public static long refund(long heldCents, int remaining, long unitPriceCents) {
        if (heldCents <= 0 || remaining <= 0 || unitPriceCents <= 0) {
            return 0;
        }
        return Math.min(heldCents, total(remaining, unitPriceCents).orElse(Long.MAX_VALUE));
    }

    /** Nombre de lots complets disponibles. */
    public static int lotsAvailable(long itemCount, int lotSize) {
        if (itemCount <= 0 || lotSize <= 0) {
            return 0;
        }
        return (int) Math.min(Integer.MAX_VALUE, itemCount / lotSize);
    }
}
