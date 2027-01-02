package fr.eriniumgroup.skyzer.shop;

import fr.eriniumgroup.skyzer.shop.catalog.Article;

/**
 * Prix d'achat au Comptoir, en centimes pour {@code count} objets d'un article achetable. {@code buyQuote} est un devis sans
 * effet ; {@code buyCommit} enregistre l'achat ; {@code buyCancel} l'efface (commande annulée ou jamais livrée).
 */
public interface PurchasePricer {

    long buyQuote(Article a, int count, long nowTick);

    void buyCommit(Article a, int count, long nowTick);

    void buyCancel(Article a, int count, long boughtTick, long nowTick);

    /** Prix fixe du catalogue : {@code buyPrice × count}, sans état. */
    PurchasePricer DEFAULT = new PurchasePricer() {
        @Override
        public long buyQuote(Article a, int count, long nowTick) {
            long unit = a.buyPrice().orElse(0);
            return count > 0 && unit > Long.MAX_VALUE / count ? Long.MAX_VALUE : unit * count;
        }

        @Override
        public void buyCommit(Article a, int count, long nowTick) {}

        @Override
        public void buyCancel(Article a, int count, long boughtTick, long nowTick) {}
    };
}
