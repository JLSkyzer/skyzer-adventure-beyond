package fr.eriniumgroup.skyzer.market;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.shop.Trend;
import fr.eriniumgroup.skyzer.shop.catalog.ArticleMarket;
import org.junit.jupiter.api.Test;

import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PurchaseMathTest {

    /** Référence 1 000, 10 % par heure, fenêtre de 12 h, plafond 500 %. */
    private static final MarketParams P = new MarketParams(1000, 1000, 0, 12, false);

    private static PurchaseState after(PurchaseState s, long n, long hour) {
        return PurchaseMath.buy(s, n, 200, hour, P).after();
    }

    private static int at(PurchaseState s, long hour) {
        return PurchaseMath.multiplier(PurchaseMath.advance(s, hour, P), P);
    }

    @Test
    void cibleEtPlafond() {
        assertEquals(10_000, PurchaseMath.target(0, P));
        assertEquals(20_000, PurchaseMath.target(1000, P));
        assertEquals(50_000, PurchaseMath.target(4000, P));
        assertEquals(50_000, PurchaseMath.target(Long.MAX_VALUE, P));
    }

    @Test
    void grosAchatPayeObjetParObjet() {
        // le prix va de 200 à 400 : 300 en moyenne
        assertEquals(299_900, PurchaseMath.buy(PurchaseState.fresh(12, 0), 1000, 200, 0, P).totalCents(), 20);
        assertEquals(200, PurchaseMath.buy(PurchaseState.fresh(12, 0), 1, 200, 0, P).totalCents());
        // 4 000 objets à 300 % en moyenne, puis 6 000 au plafond
        assertEquals(2_400_000 + 6_000_000, PurchaseMath.buy(PurchaseState.fresh(12, 0), 10_000, 200, 0, P).totalCents(), 20_000);
    }

    @Test
    void decouperNeCouteJamaisMoins() {
        PurchaseState s = PurchaseState.fresh(12, 0);
        long total = 0;
        for (int i = 0; i < 1000; i++) {
            var b = PurchaseMath.buy(s, 1, 200, 0, P);
            total += b.totalCents();
            s = b.after();
        }
        long whole = PurchaseMath.buy(PurchaseState.fresh(12, 0), 1000, 200, 0, P).totalCents();
        assertTrue(total >= whole && total <= whole + 1000, total + " contre " + whole);
    }

    @Test
    void redescendApresLaFenetre() {
        PurchaseState s = after(PurchaseState.fresh(12, 0), 4000, 0);
        assertEquals(50_000, at(s, 11));
        assertEquals(46_000, at(s, 12)); // un dixième du chemin par heure
        assertEquals(10_000, at(s, 21));
        assertEquals(10_000, at(s, 5000));
        PurchaseState steps = s;
        for (int h = 1; h <= 30; h++) {
            steps = PurchaseMath.advance(steps, h, P);
            assertEquals(at(s, h), PurchaseMath.multiplier(steps, P), "heure " + h);
        }
    }

    @Test
    void tendance() {
        PurchaseState s = after(PurchaseState.fresh(12, 0), 1000, 0);
        assertEquals(Trend.UP, PurchaseMath.trend(s, 0, P));
        assertEquals(Trend.FLAT, PurchaseMath.trend(s, 3, P));
        assertEquals(Trend.DOWN, PurchaseMath.trend(s, 12, P));
        assertEquals(Trend.FLAT, PurchaseMath.trend(s, 40, P));
    }

    /** Une commande annulée, même des heures après et parmi d'autres, ne laisse aucune trace. */
    @Test
    void annulerRevientASansAchat() {
        Random r = new Random(7);
        for (int turn = 0; turn < 200; turn++) {
            PurchaseState with = PurchaseState.fresh(12, 0), without = with;
            long hour = 0, bought = -1;
            int size = 1 + r.nextInt(5000);
            for (int i = 0; i < 8; i++) {
                hour += r.nextInt(3);
                int n = r.nextInt(1500);
                with = after(with, n, hour);
                without = after(without, n, hour);
                if (i == 2) {
                    bought = hour;
                    with = after(with, size, hour);
                }
            }
            with = PurchaseMath.cancel(with, size, bought, hour, P);
            for (long h = hour; h < hour + 30; h++) {
                assertEquals(at(without, h), at(with, h), "tour " + turn + ", heure " + h);
            }
        }
    }

    /** Quels que soient l'ordre, les volumes et le temps qui passe, revendre ne rend jamais ce qu'on a payé. */
    @Test
    void aucuneBoucleRentable() {
        Random r = new Random(11);
        MarketParams nervous = new MarketParams(16, 10_000, 0, 2, false, 1_000_000, 50_000);
        for (MarketParams p : new MarketParams[] {P, nervous}) {
            PurchaseState buy = PurchaseState.fresh(p.windowHours(), 0);
            MarketState sell = MarketState.fresh(p.windowHours(), 0);
            long hour = 0;
            for (int i = 0; i < 500; i++) {
                int n = 1 + r.nextInt(4096), unit = 1 + r.nextInt(300);
                var b = PurchaseMath.buy(buy, n, unit, hour, p);
                hour += r.nextInt(30);
                var q = MarketMath.sale(sell, n, unit, hour, p);
                assertTrue(q.totalCents() < b.totalCents(), n + " à " + unit + " : " + b.totalCents() + " puis " + q.totalCents());
                buy = b.after();
                sell = q.after();
            }
        }
    }

    @Test
    void prixFixeEtReglagesChanges() {
        MarketParams off = new MarketParams(1000, 1000, 0, 12, true);
        MarketParams flat = new MarketParams(1000, 1000, 0, 12, false, 1000, 10_000);
        for (MarketParams p : new MarketParams[] {off, flat}) {
            assertEquals(200_000, PurchaseMath.buy(PurchaseState.fresh(12, 0), 1000, 200, 0, p).totalCents());
            assertEquals(Trend.FLAT, PurchaseMath.trend(after(PurchaseState.fresh(12, 0), 1000, 0), 0, p));
        }
        PurchaseState s = after(PurchaseState.fresh(12, 0), 4000, 0);
        assertEquals(50_000, PurchaseMath.multiplier(PurchaseMath.advance(s, 0, new MarketParams(1000, 1000, 0, 3, false)), P));
        MarketParams lower = new MarketParams(1000, 1000, 0, 12, false, 1000, 15_000);
        assertEquals(15_000, PurchaseMath.multiplier(s, lower));
        assertEquals(Long.MAX_VALUE, PurchaseMath.buy(s, 1000, Long.MAX_VALUE / 2, 0, P).totalCents());
    }

    @Test
    void etatSauveEtRelu() {
        PurchaseState s = after(after(PurchaseState.fresh(12, 7), 321, 9), 50, 12);
        PurchaseState r = PurchaseState.load(s.save());
        for (long h = 12; h < 40; h++) {
            assertEquals(at(s, h), at(r, h));
        }
    }

    @Test
    void volumeDAchatDeLArticle() {
        assertEquals(64, P.withOverrides(OptionalLong.of(64), OptionalInt.empty(), OptionalInt.empty(), false).buyReferenceVolume());
        MarketParams own = P.withOverrides(OptionalLong.of(64), OptionalInt.empty(), OptionalInt.empty(), false, OptionalLong.of(800), OptionalInt.of(300));
        assertEquals(64, own.referenceVolume());
        assertEquals(800, own.buyReferenceVolume());
        assertEquals(30_000, own.capBp());
        assertEquals(1000, P.withOverrides(OptionalLong.empty(), OptionalInt.empty(), OptionalInt.empty(), false).buyReferenceVolume());
    }

    @Test
    void ancienFormatDArticleToujoursLu() {
        ArticleMarket old = ArticleMarket.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"dailySellLimit\":0,\"referenceVolume\":64,\"floorPercent\":0}")).result().orElseThrow();
        assertEquals(64, old.referenceVolume().getAsLong());
        assertTrue(old.buyReferenceVolume().isEmpty() && old.buyCapPercent().isEmpty());
        ArticleMarket full = new ArticleMarket(OptionalLong.of(64), OptionalInt.empty(), OptionalInt.empty(), false, OptionalInt.empty(),
                OptionalInt.of(0), OptionalLong.of(800), OptionalInt.of(300));
        assertEquals(full, ArticleMarket.CODEC.parse(JsonOps.INSTANCE,
                ArticleMarket.CODEC.encodeStart(JsonOps.INSTANCE, full).result().orElseThrow()).result().orElseThrow());
    }
}
