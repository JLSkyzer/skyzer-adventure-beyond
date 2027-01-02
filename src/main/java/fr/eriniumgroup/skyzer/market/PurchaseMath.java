package fr.eriniumgroup.skyzer.market;

import fr.eriniumgroup.skyzer.shop.Trend;

import java.math.BigInteger;

/**
 * Calcul pur du prix d'achat (§8), symétrique du rachat : la cible vaut {@code min(plafond, (ref + volume) / ref)}. Un achat
 * fait monter le cours tout de suite et chaque objet se paie à son propre cours, arrondi au centime supérieur : découper une
 * commande ne la rend jamais moins chère. Le cours redescend quand le volume sort de la fenêtre, et va du plafond au prix de
 * base dans le temps qu'un rachat met à remonter de zéro. Il n'est jamais sous le prix de base, ni le rachat au-dessus :
 * acheter puis revendre perd toujours.
 */
public final class PurchaseMath {

    /** Au-delà de ce nombre d'objets, ils sont payés par paquets. */
    private static final int SLICES = 4096;
    private static final BigInteger MAX = BigInteger.valueOf(Long.MAX_VALUE);

    /** Total en centimes et état après l'achat. */
    public record Purchase(long totalCents, PurchaseState after) {}

    private PurchaseMath() {}

    /** L'article garde son prix de base, quoi qu'on achète. */
    public static boolean fixed(MarketParams p) {
        return p.disabled() || p.capBp() <= MarketState.FULL;
    }

    public static int target(long volume, MarketParams p) {
        int cap = Math.max(MarketState.FULL, p.capBp());
        long ref = Math.max(1, p.buyReferenceVolume()), v = Math.max(0, volume);
        if (v / ref >= cap / MarketState.FULL) {
            return cap;
        }
        return (int) Math.min(cap, MarketState.FULL + MarketState.FULL * v / ref);
    }

    /** Baisse par heure : la même part du chemin que pour le rachat. */
    private static int step(MarketParams p) {
        return (int) Math.max(1, (long) p.recoveryBpPerHour() * (p.capBp() - MarketState.FULL) / MarketState.FULL);
    }

    private static long add(long a, long b) {
        long r = a + b;
        return r < 0 ? Long.MAX_VALUE : r;
    }

    /** Volume acheté sur la fenêtre qui finit à l'heure {@code h}. */
    private static long volume(PurchaseState s, long h) {
        long sum = 0;
        for (long k = h - s.window() + 1; k <= h; k++) {
            sum = add(sum, s.at(k));
        }
        return sum;
    }

    public static long volume(PurchaseState s) {
        return volume(s, s.hour());
    }

    private static int multiplier(PurchaseState s, long hour, MarketParams p) {
        int m = Math.min(s.baseBp(), Math.max(MarketState.FULL, p.capBp()));
        for (long k = s.hour() - s.window() + 1; k <= hour; k++) {
            m = Math.max(target(volume(s, k), p), m - step(p));
        }
        return m;
    }

    public static int multiplier(PurchaseState s, MarketParams p) {
        return fixed(p) ? MarketState.FULL : multiplier(s, s.hour(), p);
    }

    /** Fait passer le temps jusqu'à {@code nowHour} ; une heure déjà passée est sans effet. */
    public static PurchaseState advance(PurchaseState s, long nowHour, MarketParams p) {
        int window = Math.max(1, p.windowHours());
        PurchaseState a = s;
        if (a.window() != window) {
            // réglage changé : le volume est reporté dans l'heure courante
            PurchaseState sized = new PurchaseState(a.hour(), multiplier(a, p), new long[2 * window]);
            sized.volumes()[(int) Math.floorMod(a.hour(), 2L * window)] = volume(a);
            a = sized;
        }
        if (nowHour <= a.hour()) {
            return a;
        }
        int cap = Math.max(MarketState.FULL, p.capBp());
        if (nowHour - a.hour() > 2L * window + (cap - MarketState.FULL) / step(p) + 1) {
            return PurchaseState.fresh(window, nowHour);
        }
        long[] v = a.volumes().clone();
        int base = a.baseBp();
        for (long h = a.hour(); h < nowHour; h++) {
            PurchaseState at = new PurchaseState(h, base, v);
            base = Math.max(target(volume(at, h - window + 1), p), Math.min(base, cap) - step(p));
            v[(int) Math.floorMod(h + 1, (long) v.length)] = 0;
        }
        return new PurchaseState(nowHour, base, v);
    }

    /** Achat de {@code count} objets au prix de base {@code unitCents}. L'état d'entrée n'est pas modifié. */
    public static Purchase buy(PurchaseState s, long count, long unitCents, long nowHour, MarketParams p) {
        long n = Math.max(0, count);
        BigInteger unit = BigInteger.valueOf(Math.max(0, unitCents));
        if (fixed(p)) {
            return new Purchase(unit.multiply(BigInteger.valueOf(n)).min(MAX).longValue(), s);
        }
        PurchaseState a = advance(s, nowHour, p);
        long volume = volume(a), slice = Math.max(1, (n + SLICES - 1) / SLICES);
        int m = multiplier(a, p);
        int last = Math.max(m, target(add(volume, n), p));
        BigInteger sum = BigInteger.ZERO;
        for (long done = 0; done < n; ) {
            if (m == last) {
                // le cours ne bougera plus
                sum = sum.add(BigInteger.valueOf(n - done).multiply(BigInteger.valueOf(2L * m)));
                break;
            }
            long part = Math.min(slice, n - done);
            done += part;
            int next = Math.max(m, target(add(volume, done), p));
            // un objet se paie au cours affiché avant lui : le premier coûte donc le prix de base
            sum = sum.add(BigInteger.valueOf(part).multiply(BigInteger.valueOf(part == 1 ? 2L * m : (long) m + next)));
            m = next;
        }
        BigInteger two = BigInteger.valueOf(2L * MarketState.FULL);
        long total = unit.multiply(sum).add(two.subtract(BigInteger.ONE)).divide(two).min(MAX).longValue();
        return new Purchase(total, with(a, a.hour(), n));
    }

    /** Annule un achat fait à l'heure {@code boughtHour} : le cours redevient ce qu'il serait sans lui. */
    public static PurchaseState cancel(PurchaseState s, long count, long boughtHour, long nowHour, MarketParams p) {
        PurchaseState a = advance(s, nowHour, p);
        return with(a, boughtHour, -Math.min(a.at(boughtHour), Math.max(0, count)));
    }

    private static PurchaseState with(PurchaseState s, long hour, long change) {
        if (change == 0) {
            return s;
        }
        long[] v = s.volumes().clone();
        int i = (int) Math.floorMod(hour, (long) v.length);
        v[i] = add(v[i], change);
        return new PurchaseState(s.hour(), s.baseBp(), v);
    }

    /** ▲ monté dans l'heure courante, ▼ en train de redescendre, = sinon. */
    public static Trend trend(PurchaseState s, long nowHour, MarketParams p) {
        if (fixed(p)) {
            return Trend.FLAT;
        }
        PurchaseState a = advance(s, nowHour, p);
        int now = multiplier(a, p), before = multiplier(a, a.hour() - 1, p);
        return now > before ? Trend.UP : now < before ? Trend.DOWN : Trend.FLAT;
    }
}
