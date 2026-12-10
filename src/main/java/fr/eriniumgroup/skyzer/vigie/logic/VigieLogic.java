package fr.eriniumgroup.skyzer.vigie.logic;

import java.math.BigInteger;
import java.util.function.ToLongFunction;

/** Calcul pur de la sortie redstone. */
public final class VigieLogic {

    private VigieLogic() {}

    /** Toutes les conditions ({@code AND}) ou au moins une ({@code OR}) ; une liste vide est fausse. */
    public static boolean combined(VigieSettings s, ToLongFunction<WatchedItem> count) {
        if (s.conditions().isEmpty()) {
            return false;
        }
        boolean all = s.combinator() == Combinator.AND;
        for (Condition c : s.conditions()) {
            boolean ok = c.op().test(count.applyAsLong(c.item()), c.threshold());
            if (ok != all) {
                return ok;
            }
        }
        return all;
    }

    /** {@code floor(15 · (q - min) / (max - min))}, borné à 0..15, sans débordement. */
    public static int analog(long q, long min, long max) {
        if (q <= min) {
            return 0;
        }
        if (q >= max) {
            return 15;
        }
        BigInteger num = BigInteger.valueOf(q).subtract(BigInteger.valueOf(min)).multiply(BigInteger.valueOf(15));
        return num.divide(BigInteger.valueOf(max).subtract(BigInteger.valueOf(min))).intValueExact();
    }

    /** Signal 0..15. En analogique, les conditions éventuelles servent de verrou. */
    public static int signal(VigieSettings s, ToLongFunction<WatchedItem> count) {
        if (s.mode() == OutputMode.BINARY) {
            return combined(s, count) ? 15 : 0;
        }
        if (s.analogItem().isEmpty() || (!s.conditions().isEmpty() && !combined(s, count))) {
            return 0;
        }
        return analog(count.applyAsLong(s.analogItem().get()), s.analogMin(), s.analogMax());
    }
}
