package fr.eriniumgroup.skyzer.market;

import fr.eriniumgroup.skyzer.shop.Trend;

import java.math.BigInteger;

/**
 * Calcul pur du marché vivant (§8) : aucun état global, aucun type de jeu. Le volume vendu par tout le serveur est rangé
 * en seaux horaires sur une fenêtre glissante ; la cible vaut {@code max(plancher, ref / (ref + volume))}. Une vente fait
 * tomber le multiplicateur tout de suite et se paie au multiplicateur moyen avant / après (fractionner ne rapporte pas
 * plus) ; la remontée est lente, d'au plus {@code recoveryBpPerHour} par heure écoulée.
 */
public final class MarketMath {

    private static final BigInteger MAX = BigInteger.valueOf(Long.MAX_VALUE);

    private MarketMath() {}

    public static int target(long referenceVolume, long volume, int floorBp) {
        long ref = Math.max(1, referenceVolume);
        BigInteger t = BigInteger.valueOf(MarketState.FULL).multiply(BigInteger.valueOf(ref))
                .divide(BigInteger.valueOf(ref).add(BigInteger.valueOf(Math.max(0, volume))));
        return Math.max(floorBp, t.intValue());
    }

    /** Volume total de la fenêtre, borné à {@code Long.MAX_VALUE}. */
    public static long volume(MarketState s) {
        long sum = 0;
        for (long v : s.buckets()) {
            sum = saturatedAdd(sum, v);
        }
        return sum;
    }

    private static long saturatedAdd(long a, long b) {
        long r = a + b;
        return r < 0 ? Long.MAX_VALUE : r;
    }

    /** Remet les seaux à la largeur voulue (réglage changé) : le volume est reporté dans l'heure courante. */
    private static long[] sized(MarketState s, int window) {
        if (s.buckets().length == window) {
            return s.buckets().clone();
        }
        long[] b = new long[window];
        b[(int) Math.floorMod(s.lastHour(), (long) window)] = volume(s);
        return b;
    }

    /** Fait passer le temps jusqu'à {@code nowHour} ; sans effet si cette heure est déjà passée. */
    public static MarketState advance(MarketState s, long nowHour, MarketParams p) {
        if (nowHour <= s.lastHour()) {
            return s;
        }
        int window = Math.max(1, p.windowHours());
        int step = Math.max(1, p.recoveryBpPerHour());
        long enough = window + (MarketState.FULL + step - 1L) / step + 1;
        if (nowHour - s.lastHour() > enough) {
            return new MarketState(MarketState.FULL, nowHour, new long[window], s.lastDropHour());
        }
        int m = s.multiplierBp();
        long[] b = sized(s, window);
        for (long k = s.lastHour() + 1; k <= nowHour; k++) {
            // l'heure k commence vide : l'heure k - fenêtre en sort
            b[(int) Math.floorMod(k, (long) window)] = 0;
            int t = target(p.referenceVolume(), volume(new MarketState(m, k, b, 0)), p.floorBp());
            m = (int) Math.min(t, (long) m + step);
        }
        return new MarketState(m, nowHour, b, s.lastDropHour());
    }

    /** Vente de {@code count} unités au prix de base {@code unitCents}. L'état d'entrée n'est pas modifié. */
    public static SaleQuote sale(MarketState s, long count, long unitCents, long nowHour, MarketParams p) {
        BigInteger base = BigInteger.valueOf(Math.max(0, unitCents)).multiply(BigInteger.valueOf(Math.max(0, count)));
        if (p.disabled()) {
            return new SaleQuote(base.min(MAX).longValue(), s);
        }
        MarketState a = advance(s, nowHour, p);
        // une arrivée datée d'avant la dernière heure vue compte dans l'heure courante : le temps ne recule pas
        long hour = Math.max(nowHour, a.lastHour());
        int before = a.multiplierBp();
        long[] b = sized(a, Math.max(1, p.windowHours()));
        int i = (int) Math.floorMod(hour, (long) b.length);
        b[i] = saturatedAdd(b[i], Math.max(0, count));
        int after = Math.min(before, target(p.referenceVolume(), volume(new MarketState(before, hour, b, 0)), p.floorBp()));
        long total = base.multiply(BigInteger.valueOf((long) before + after))
                .divide(BigInteger.valueOf(2L * MarketState.FULL)).min(MAX).longValue();
        return new SaleQuote(total, new MarketState(after, hour, b, after < before ? hour : a.lastDropHour()));
    }

    /** ▼ baisse dans l'heure courante, ▲ remontée en cours (sous la cible), = sinon. */
    public static Trend trend(MarketState s, long nowHour, MarketParams p) {
        if (p.disabled()) {
            return Trend.FLAT;
        }
        MarketState a = advance(s, nowHour, p);
        if (a.lastDropHour() == a.lastHour()) {
            return Trend.DOWN;
        }
        return a.multiplierBp() < target(p.referenceVolume(), volume(a), p.floorBp()) ? Trend.UP : Trend.FLAT;
    }
}
