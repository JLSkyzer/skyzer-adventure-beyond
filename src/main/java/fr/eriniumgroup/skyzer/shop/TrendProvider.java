package fr.eriniumgroup.skyzer.shop;

import fr.eriniumgroup.skyzer.shop.catalog.Article;

/** Tendance d'un article (M5 la fournit depuis le marché vivant). */
public interface TrendProvider {

    /** Tendance du prix de rachat. */
    Trend trend(Article a, long nowTick);

    /** Tendance du prix d'achat. */
    default Trend buyTrend(Article a, long nowTick) {
        return Trend.FLAT;
    }

    TrendProvider DEFAULT = (a, now) -> Trend.FLAT;
}
