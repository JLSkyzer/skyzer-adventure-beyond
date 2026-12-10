package fr.eriniumgroup.skyzer.market;

/** Résultat d'une vente simulée : total en centimes et état du marché après elle. */
public record SaleQuote(long totalCents, MarketState after) {}
