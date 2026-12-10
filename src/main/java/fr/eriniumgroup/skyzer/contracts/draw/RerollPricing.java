package fr.eriniumgroup.skyzer.contracts.draw;

/** Prix du prochain reroll du jour : gratuits, puis paliers croissants (le dernier se répète). */
public record RerollPricing(int freePerDay, long[] prices) {

    public long priceOf(int rerollsAlreadyToday) {
        if (rerollsAlreadyToday < freePerDay || prices.length == 0) {
            return 0;
        }
        return prices[Math.min(rerollsAlreadyToday - freePerDay, prices.length - 1)];
    }
}
