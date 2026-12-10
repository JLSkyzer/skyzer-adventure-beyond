package fr.eriniumgroup.skyzer.actionlog;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;

/** Régions de 512 × 512 blocs, unité de l'index. */
public final class Regions {

    private static final int SHIFT = 9;

    private Regions() {}

    public static long key(int x, int z) {
        return pack(x >> SHIFT, z >> SHIFT);
    }

    /** Régions touchées par le carré de côté {@code 2 * radius + 1} centré sur ({@code x}, {@code z}). */
    public static LongSet keysAround(int x, int z, int radius) {
        LongOpenHashSet out = new LongOpenHashSet();
        for (int rx = (x - radius) >> SHIFT; rx <= (x + radius) >> SHIFT; rx++) {
            for (int rz = (z - radius) >> SHIFT; rz <= (z + radius) >> SHIFT; rz++) {
                out.add(pack(rx, rz));
            }
        }
        return out;
    }

    private static long pack(int rx, int rz) {
        return ((long) rx << 32) | (rz & 0xFFFFFFFFL);
    }
}
