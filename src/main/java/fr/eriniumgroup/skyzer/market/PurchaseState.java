package fr.eriniumgroup.skyzer.market;

import net.minecraft.nbt.CompoundTag;

/**
 * Achats d'un article au Comptoir : le volume de chaque heure sur deux fenêtres, et le multiplicateur d'avant la dernière
 * fenêtre. Le cours se recalcule à partir de là ({@link PurchaseMath}) : effacer un achat annulé efface tout son effet.
 *
 * @param hour    dernière heure de marché vue
 * @param baseBp  multiplicateur à la fin de l'heure {@code hour - fenêtre}
 * @param volumes anneau de deux fenêtres : l'heure {@code h} est à l'indice {@code h mod longueur}
 */
public record PurchaseState(long hour, int baseBp, long[] volumes) {

    public static PurchaseState fresh(int windowHours, long hour) {
        return new PurchaseState(hour, MarketState.FULL, new long[2 * Math.max(1, windowHours)]);
    }

    int window() {
        return volumes.length / 2;
    }

    /** Volume d'une heure encore suivie, sinon 0. */
    long at(long h) {
        return h > hour || h <= hour - volumes.length ? 0 : volumes[(int) Math.floorMod(h, (long) volumes.length)];
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putLong("Hour", hour);
        t.putInt("Base", baseBp);
        t.putLongArray("Volumes", volumes.clone());
        return t;
    }

    public static PurchaseState load(CompoundTag t) {
        long[] v = t.getLongArray("Volumes");
        return new PurchaseState(t.getLong("Hour"), Math.max(MarketState.FULL, t.getInt("Base")),
                v.length < 2 || v.length % 2 != 0 ? new long[2] : v);
    }
}
