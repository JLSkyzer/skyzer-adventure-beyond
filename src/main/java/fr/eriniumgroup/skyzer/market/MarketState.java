package fr.eriniumgroup.skyzer.market;

import net.minecraft.nbt.CompoundTag;

/**
 * État du marché d'un article : multiplicateur courant, dernière heure de marché vue, volume vendu rangé en seaux
 * horaires (anneau de la largeur de la fenêtre) et heure de la dernière baisse.
 */
public record MarketState(int multiplierBp, long lastHour, long[] buckets, long lastDropHour) {

    public static final int FULL = 10_000;

    public static MarketState fresh(int windowHours, long hour) {
        return new MarketState(FULL, hour, new long[Math.max(1, windowHours)], Long.MIN_VALUE);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("Multiplier", multiplierBp);
        t.putLong("Hour", lastHour);
        t.putLongArray("Buckets", buckets.clone());
        t.putLong("Drop", lastDropHour);
        return t;
    }

    public static MarketState load(CompoundTag t) {
        long[] b = t.getLongArray("Buckets");
        return new MarketState(t.getInt("Multiplier"), t.getLong("Hour"), b.length == 0 ? new long[1] : b, t.getLong("Drop"));
    }
}
