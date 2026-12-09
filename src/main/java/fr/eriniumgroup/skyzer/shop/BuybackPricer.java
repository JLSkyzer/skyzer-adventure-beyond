package fr.eriniumgroup.skyzer.shop;

import fr.eriniumgroup.skyzer.shop.catalog.Article;

/**
 * Prix de rachat. {@code quote} est un devis sans effet ; {@code commit} enregistre la vente (M5 y branche le marché
 * vivant). Totaux en centimes pour {@code count} unités.
 */
public interface BuybackPricer {

    long quote(Article a, int count, long nowTick);

    long commit(Article a, int count, long nowTick);

    /** Prix fixe du catalogue : {@code sellPrice × count}, sans état. */
    BuybackPricer DEFAULT = new BuybackPricer() {
        @Override
        public long quote(Article a, int count, long nowTick) {
            return a.sellPrice().orElse(0) * count;
        }

        @Override
        public long commit(Article a, int count, long nowTick) {
            return quote(a, count, nowTick);
        }
    };
}
