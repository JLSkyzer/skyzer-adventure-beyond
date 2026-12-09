package fr.eriniumgroup.skyzer.shop;

import fr.eriniumgroup.skyzer.shop.catalog.Article;

/** Tendance d'un article (M5 la fournit depuis le marché vivant). */
public interface TrendProvider {

    Trend trend(Article a, long nowTick);

    TrendProvider DEFAULT = (a, now) -> Trend.FLAT;
}
