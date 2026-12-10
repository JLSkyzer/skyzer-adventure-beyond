package fr.eriniumgroup.skyzer.space.moon;

import javax.annotation.Nullable;
import java.util.Random;
import java.util.function.DoubleBinaryOperator;

/**
 * Relief lunaire, sans aucun type de Minecraft : ondulation douce (bruit fourni) et cratères analytiques, un au plus
 * par cellule. Les cratères sont plus petits que la cellule : le voisinage 3 x 3 suffit.
 */
public final class LunarTerrain {

    public record Params(int baseHeight, double amplitude, int craterCell, double craterChance, int minRadius,
                         int maxRadius, double fusioniteChance) {
        public static final Params DEFAULT = new Params(70, 6, 96, 0.55, 8, 30, 0.25);
    }

    public record Crater(int cx, int cz, int radius, boolean fusionite) {}

    private final long seed;
    private final Params params;
    private final DoubleBinaryOperator noise;

    /** @param noise bruit continu dans [-1, 1]. */
    public LunarTerrain(long seed, Params params, DoubleBinaryOperator noise) {
        this.seed = seed;
        this.params = params;
        this.noise = noise;
    }

    public Params params() {
        return params;
    }

    @Nullable
    public Crater craterOfCell(int i, int j) {
        Random r = new Random(seed ^ (i * 341873128712L) ^ (j * 132897987541L));
        r.nextInt(); // les premiers tirages de graines voisines sont corrélés
        if (r.nextDouble() >= params.craterChance()) {
            return null;
        }
        int cx = i * params.craterCell() + r.nextInt(params.craterCell());
        int cz = j * params.craterCell() + r.nextInt(params.craterCell());
        int radius = params.minRadius() + r.nextInt(params.maxRadius() - params.minRadius() + 1);
        return new Crater(cx, cz, radius, r.nextDouble() < params.fusioniteChance());
    }

    /** Cratère dont la cuvette contient (x, z), le plus proche de son centre s'il y en a plusieurs. */
    @Nullable
    public Crater craterAt(int x, int z) {
        Crater best = null;
        double bestRatio = 1;
        int ci = Math.floorDiv(x, params.craterCell());
        int cj = Math.floorDiv(z, params.craterCell());
        for (int i = ci - 1; i <= ci + 1; i++) {
            for (int j = cj - 1; j <= cj + 1; j++) {
                Crater c = craterOfCell(i, j);
                if (c == null) {
                    continue;
                }
                double ratio = Math.hypot(x - c.cx(), z - c.cz()) / c.radius();
                if (ratio < bestRatio) {
                    best = c;
                    bestRatio = ratio;
                }
            }
        }
        return best;
    }

    public int height(int x, int z) {
        double h = params.baseHeight() + params.amplitude() * noise.applyAsDouble(x / 160.0, z / 160.0);
        int ci = Math.floorDiv(x, params.craterCell());
        int cj = Math.floorDiv(z, params.craterCell());
        for (int i = ci - 1; i <= ci + 1; i++) {
            for (int j = cj - 1; j <= cj + 1; j++) {
                Crater c = craterOfCell(i, j);
                if (c == null) {
                    continue;
                }
                double r = c.radius();
                double d = Math.hypot(x - c.cx(), z - c.cz());
                if (d < r) {
                    // cuvette qui rejoint le rebord (+0,08 R) à d = R
                    h += -0.35 * r + 0.43 * r * (d / r) * (d / r);
                } else if (d < 1.25 * r) {
                    h += 0.08 * r * (1 - (d - r) / (0.25 * r));
                }
            }
        }
        return (int) Math.floor(h);
    }
}
