package fr.eriniumgroup.skyzer.essentials.rtp;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;

/** Tirage pur d'un point dans un anneau. */
public final class RtpSearch {

    private RtpSearch() {}

    /** Point (x, 0, z) dans l'anneau {@code [min, max]} autour du centre, uniforme en surface. */
    public static BlockPos candidate(RandomSource r, int centerX, int centerZ, int minRadius, int maxRadius) {
        double lo = (double) minRadius * minRadius, hi = (double) maxRadius * maxRadius;
        double radius = Math.sqrt(lo + r.nextDouble() * (hi - lo));
        double angle = r.nextDouble() * Math.PI * 2;
        return new BlockPos(centerX + (int) Math.round(Math.cos(angle) * radius), 0, centerZ + (int) Math.round(Math.sin(angle) * radius));
    }

    public static boolean isInRing(int dx, int dz, int min, int max) {
        long d2 = (long) dx * dx + (long) dz * dz;
        return d2 >= (long) min * min && d2 <= (long) max * max;
    }
}
