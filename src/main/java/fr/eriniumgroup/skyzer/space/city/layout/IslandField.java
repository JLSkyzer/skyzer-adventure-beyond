package fr.eriniumgroup.skyzer.space.city.layout;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Champ d'îles flottantes : chaque colonne ne dépend que de (x, z) et de la graine, donc ni couture ni trou entre deux
 * chunks, quel que soit l'ordre de génération. Fonction pure, sans état modifiable (appelée par les fils de génération).
 */
public final class IslandField {

    public static final int CELL = 96;
    public static final int MAX_DISTANCE = 3000;

    private final long seed;
    private final SimplexNoise topNoise;
    private final SimplexNoise bottomNoise;

    public IslandField(long seed) {
        this.seed = seed;
        this.topNoise = new SimplexNoise(RandomSource.create(seed + 1));
        this.bottomNoise = new SimplexNoise(RandomSource.create(seed + 2));
    }

    public static double chance(double distance) {
        return distance > MAX_DISTANCE ? 0 : Math.max(0.15, 0.9 - 0.75 * distance / 2400);
    }

    @Nullable
    private Island cell(int i, int j) {
        RandomSource r = RandomSource.create(seed ^ i * 341873128712L ^ j * 132897987541L);
        double distance = Math.hypot(i * CELL + CELL / 2.0, j * CELL + CELL / 2.0);
        if (r.nextDouble() >= chance(distance)) {
            return null;
        }
        int cx = i * CELL + 8 + r.nextInt(CELL - 16);
        int cz = j * CELL + 8 + r.nextInt(CELL - 16);
        int cy = 80 + r.nextInt(51);
        int radius = 10 + (int) (r.nextDouble() * (distance < 1200 ? 30 : 18));
        for (CityAnchors a : CityAnchors.values()) {
            if (Math.hypot(cx - a.x(), cz - a.z()) < a.radius() + 40) {
                return null;
            }
        }
        // une île haute ne doit pas boucher un pont (y = 100) : elle passe dessous ou n'existe pas
        if (cy + 3 >= CityLayout.BRIDGE_Y - 3 && CityLayout.nearBridge(cx, cz, radius + 4)) {
            return null;
        }
        return new Island(cx, cy, cz, radius, false);
    }

    /** Ancres et îles des cellules voisines : tout ce qui peut couvrir la colonne (rayon 40 &lt; une cellule). */
    public List<Island> islandsNear(int x, int z) {
        List<Island> out = new ArrayList<>();
        for (CityAnchors a : CityAnchors.values()) {
            out.add(a.island());
        }
        int ci = Math.floorDiv(x, CELL);
        int cj = Math.floorDiv(z, CELL);
        for (int i = ci - 1; i <= ci + 1; i++) {
            for (int j = cj - 1; j <= cj + 1; j++) {
                Island island = cell(i, j);
                if (island != null) {
                    out.add(island);
                }
            }
        }
        return out;
    }

    /** {@code {bas, haut}} de la colonne, ou {@code null} au-dessus du vide. */
    @Nullable
    public int[] column(int x, int z) {
        return column(x, z, islandsNear(x, z));
    }

    /** Variante pour un appelant qui a déjà les îles du voisinage (même cellule). */
    @Nullable
    public int[] column(int x, int z, List<Island> islands) {
        int bottom = Integer.MAX_VALUE;
        int top = Integer.MIN_VALUE;
        for (Island island : islands) {
            double dx = x - island.cx();
            double dz = z - island.cz();
            double d2 = dx * dx + dz * dz;
            double r2 = (double) island.radius() * island.radius();
            if (d2 >= r2) {
                continue;
            }
            double f = 1 - d2 / r2;
            int t = island.anchor() ? CityAnchors.TOP_Y
                    : island.cy() + (int) Math.round(3 * topNoise.getValue(x / 40.0, z / 40.0) * f);
            int b = island.cy() - (int) Math.round(0.85 * island.radius() * Math.sqrt(f)
                    + 2 * bottomNoise.getValue(x / 17.0, z / 17.0));
            b = Math.min(b, t - 1);
            bottom = Math.min(bottom, b);
            top = Math.max(top, t);
        }
        return top == Integer.MIN_VALUE ? null : new int[] {bottom, top};
    }

    public boolean solid(int x, int y, int z) {
        int[] c = column(x, z);
        return c != null && y >= c[0] && y <= c[1];
    }
}
