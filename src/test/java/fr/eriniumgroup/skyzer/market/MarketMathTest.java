package fr.eriniumgroup.skyzer.market;

import fr.eriniumgroup.skyzer.shop.Trend;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.OptionalInt;
import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarketMathTest {

    private static final MarketParams P = new MarketParams(1000, 1000, 3000, 12, false);

    @Test
    void cibleSelonLeVolume() {
        assertEquals(10000, MarketMath.target(1000, 0, 3000));
        assertEquals(5000, MarketMath.target(1000, 1000, 3000));
        assertEquals(3000, MarketMath.target(1000, 10000, 3000)); // 909 -> plancher 30 %
    }

    @Test
    void venteDeMilleAuMultiplicateurMoyen() {
        SaleQuote q = MarketMath.sale(MarketState.fresh(12, 0), 1000, 200, 0, P);
        assertEquals(150_000, q.totalCents());
        assertEquals(5000, q.after().multiplierBp());
    }

    @Test
    void venteMassiveTombeAuPlancher() {
        SaleQuote q = MarketMath.sale(MarketState.fresh(12, 0), 10_000, 200, 0, P);
        assertEquals(1_300_000, q.totalCents());
        assertEquals(3000, q.after().multiplierBp());
    }

    @Test
    void fractionnerNeRapportePasPlus() {
        MarketState s = MarketState.fresh(12, 0);
        long total = 0;
        for (int i = 0; i < 10; i++) {
            SaleQuote q = MarketMath.sale(s, 100, 200, 0, P);
            total += q.totalCents();
            s = q.after();
        }
        assertTrue(total <= 150_000, "fractionné : " + total);
        assertEquals(5000, s.multiplierBp());
    }

    @Test
    void remonteeLenteApresLaFenetre() {
        MarketState s = MarketMath.sale(MarketState.fresh(12, 0), 1000, 200, 0, P).after();
        assertEquals(5000, MarketMath.advance(s, 11, P).multiplierBp());
        assertEquals(6000, MarketMath.advance(s, 12, P).multiplierBp());
        assertEquals(7000, MarketMath.advance(s, 13, P).multiplierBp());
        assertEquals(10000, MarketMath.advance(s, 16, P).multiplierBp());
        assertEquals(10000, MarketMath.advance(s, 500, P).multiplierBp());
    }

    @Test
    void advanceEstIncremental() {
        MarketState s = MarketMath.sale(MarketState.fresh(12, 0), 1000, 200, 0, P).after();
        MarketState a = MarketMath.advance(MarketMath.advance(s, 5, P), 13, P);
        MarketState b = MarketMath.advance(s, 13, P);
        assertEquals(b.multiplierBp(), a.multiplierBp());
        assertEquals(b.lastHour(), a.lastHour());
        assertArrayEquals(b.buckets(), a.buckets());
    }

    @Test
    void tendance() {
        MarketState s = MarketMath.sale(MarketState.fresh(12, 0), 1000, 200, 0, P).after();
        assertEquals(Trend.DOWN, MarketMath.trend(s, 0, P));
        assertEquals(Trend.FLAT, MarketMath.trend(s, 1, P));
        assertEquals(Trend.UP, MarketMath.trend(s, 12, P));
        assertEquals(Trend.FLAT, MarketMath.trend(s, 16, P));
    }

    @Test
    void marcheDesactive() {
        MarketParams off = new MarketParams(1000, 1000, 3000, 12, true);
        assertEquals(200_000, MarketMath.sale(MarketState.fresh(12, 0), 1000, 200, 0, off).totalCents());
        assertEquals(Trend.FLAT, MarketMath.trend(MarketState.fresh(12, 0), 0, off));
    }

    @Test
    void surchargeParArticle() {
        MarketParams o = P.withOverrides(OptionalLong.of(4000), OptionalInt.of(25), OptionalInt.empty(), false);
        assertEquals(4000, o.referenceVolume());
        assertEquals(2500, o.recoveryBpPerHour());
        assertEquals(3000, o.floorBp());
        assertEquals(8000, MarketMath.target(o.referenceVolume(), 1000, o.floorBp()));
    }

    @Test
    void pasDeDebordement() {
        SaleQuote q = MarketMath.sale(MarketState.fresh(12, 0), 1000, Long.MAX_VALUE / 2, 0, P);
        assertEquals(Long.MAX_VALUE, q.totalCents());
    }

    @Test
    void etatSauveEtRelu() {
        MarketState s = MarketMath.sale(MarketState.fresh(12, 7), 321, 200, 9, P).after();
        CompoundTag t = s.save();
        MarketState r = MarketState.load(t);
        assertEquals(s.multiplierBp(), r.multiplierBp());
        assertEquals(s.lastHour(), r.lastHour());
        assertEquals(s.lastDropHour(), r.lastDropHour());
        assertArrayEquals(s.buckets(), r.buckets());
    }
}
