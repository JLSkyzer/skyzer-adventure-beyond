package fr.eriniumgroup.skyzer.schem.terrain;

import fr.eriniumgroup.skyzer.schem.SchemFile;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Calculs purs du terrassement : emprise, couronne de raccord, découpage du remblai. */
public final class TerrainShaper {

    public enum LayerKind { STONE, SUBSURFACE, SURFACE }

    /** Tranche de remblai de {@code fromY} à {@code toY} inclus. */
    public record FillLayer(int fromY, int toY, LayerKind kind) {}

    private static final String VOID = "minecraft:structure_void";

    private TerrainShaper() {}

    /** Colonnes {@code [x][z]} (indices du fichier) dont au moins une case de y ≤ {@code solIndexY} n'est pas du vide de structure. */
    public static boolean[][] footprint(SchemFile f, int solIndexY) {
        boolean[][] r = new boolean[f.width()][f.length()];
        int top = Math.min(solIndexY, f.height() - 1);
        for (int x = 0; x < f.width(); x++) {
            for (int z = 0; z < f.length(); z++) {
                for (int y = 0; y <= top; y++) {
                    if (!f.palette().get(f.paletteIndexAt(x, y, z)).equals(VOID)) {
                        r[x][z] = true;
                        break;
                    }
                }
            }
        }
        return r;
    }

    private static final int[][] N4 = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /**
     * Couronne autour de l'emprise (mêmes dimensions que la grille) : cible lissée (pas de Hermite) puis relaxation pour qu'aucune colonne
     * ne diffère de plus de 1 de ses quatre voisines.
     */
    public static RingPlan planRing(HeightGrid natural, boolean[][] footprint, int baseY, int ringWidth) {
        int w = natural.width(), l = natural.length();
        int[][] dist = new int[w][l];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < l; z++) {
                dist[x][z] = footprint[x][z] ? 0 : Integer.MAX_VALUE;
                if (footprint[x][z]) {
                    queue.add(new int[]{x, z});
                }
            }
        }
        while (!queue.isEmpty()) {   // distance de Tchebychev : huit voisins
            int[] c = queue.poll();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int nx = c[0] + dx, nz = c[1] + dz;
                    if ((dx != 0 || dz != 0) && nx >= 0 && nz >= 0 && nx < w && nz < l && dist[nx][nz] == Integer.MAX_VALUE) {
                        dist[nx][nz] = dist[c[0]][c[1]] + 1;
                        queue.add(new int[]{nx, nz});
                    }
                }
            }
        }
        int[][] target = new int[w][l];
        boolean[][] ring = new boolean[w][l];
        List<int[]> order = new ArrayList<>();
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < l; z++) {
                int nat = natural.local(x, z);
                int d = dist[x][z];
                if (footprint[x][z]) {
                    target[x][z] = baseY;
                } else if (d <= ringWidth) {
                    double t = d / (double) ringWidth;
                    double s = t * t * (3 - 2 * t);
                    target[x][z] = (int) Math.round(baseY + (nat - baseY) * s);
                    ring[x][z] = true;
                    order.add(new int[]{x, z, d});
                } else {
                    target[x][z] = nat;
                }
            }
        }
        order.sort((a, b) -> Integer.compare(a[2], b[2]));
        for (int pass = 0; pass < 1000; pass++) {
            boolean changed = false;
            for (int[] c : order) {
                int x = c[0], z = c[1], d = c[2];
                for (int[] n : N4) {
                    int nx = x + n[0], nz = z + n[1];
                    if (nx < 0 || nz < 0 || nx >= w || nz >= l) {
                        continue;
                    }
                    boolean fixedNeighbour = !ring[nx][nz];             // emprise ou terrain naturel : ne bouge pas
                    if (!fixedNeighbour && dist[nx][nz] > d) {
                        continue;                                       // le plus éloigné de l'emprise s'adapte
                    }
                    int diff = target[x][z] - target[nx][nz];
                    if (diff > 1) {
                        target[x][z] = target[nx][nz] + 1;
                        changed = true;
                    } else if (diff < -1) {
                        target[x][z] = target[nx][nz] - 1;
                        changed = true;
                    }
                }
            }
            if (!changed) {
                break;
            }
        }
        List<int[]> violations = new ArrayList<>();
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < l; z++) {
                for (int[] n : N4) {
                    int nx = x + n[0], nz = z + n[1];
                    if (nx >= 0 && nz >= 0 && nx < w && nz < l && Math.abs(target[x][z] - target[nx][nz]) > 1) {
                        violations.add(new int[]{x, z});
                        break;
                    }
                }
            }
        }
        return new RingPlan(target, ring, footprint, violations);
    }

    /** Remblai de {@code naturalTop + 1} à {@code fillTop} : pierre, puis sous-surface, puis une surface, du bas vers le haut. */
    public static List<FillLayer> fillLayers(int naturalTop, int fillTop, int surfaceDepth, int subDepth) {
        List<FillLayer> r = new ArrayList<>();
        int n = fillTop - naturalTop;
        if (n <= 0) {
            return r;
        }
        int surf = Math.min(surfaceDepth, n);
        int sub = Math.min(subDepth, n - surf);
        int stone = n - surf - sub;
        int y = naturalTop + 1;
        if (stone > 0) {
            r.add(new FillLayer(y, y + stone - 1, LayerKind.STONE));
            y += stone;
        }
        if (sub > 0) {
            r.add(new FillLayer(y, y + sub - 1, LayerKind.SUBSURFACE));
            y += sub;
        }
        if (surf > 0) {
            r.add(new FillLayer(y, y + surf - 1, LayerKind.SURFACE));
        }
        return r;
    }
}
