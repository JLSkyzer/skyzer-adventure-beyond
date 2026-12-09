package fr.eriniumgroup.skyzer.core.text;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.MutableComponent;

/** Formats communs : durées lisibles (deux unités au plus) et positions approchées. */
public final class Formats {

    private Formats() {}

    public static MutableComponent duration(long millis) {
        long s = Math.max(0, millis) / 1000;
        long d = s / 86400, h = (s % 86400) / 3600, m = (s % 3600) / 60, sec = s % 60;
        if (d >= 1) {
            return pair("days", d, "hours", h);
        }
        if (h >= 1) {
            return pair("hours", h, "minutes", m);
        }
        if (m >= 1) {
            return pair("minutes", m, "seconds", sec);
        }
        return unit("seconds", sec);
    }

    private static MutableComponent unit(String unit, long v) {
        return Texts.tr("format.duration." + unit, v);
    }

    private static MutableComponent pair(String a, long av, String b, long bv) {
        if (bv == 0) {
            return unit(a, av);
        }
        return Texts.tr("format.duration.pair", unit(a, av), unit(b, bv));
    }

    /** Arrondit chaque coordonnée au multiple de {@code grid} le plus proche. */
    public static BlockPos approxPos(BlockPos p, int grid) {
        if (grid <= 0) {
            throw new IllegalArgumentException("grid doit être > 0");
        }
        return new BlockPos(snap(p.getX(), grid), snap(p.getY(), grid), snap(p.getZ(), grid));
    }

    private static int snap(int c, int grid) {
        return Math.floorDiv(c + grid / 2, grid) * grid;
    }
}
