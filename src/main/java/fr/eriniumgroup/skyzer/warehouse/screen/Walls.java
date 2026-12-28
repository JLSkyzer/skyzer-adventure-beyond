package fr.eriniumgroup.skyzer.warehouse.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Comment des écrans collés forment de grands écrans : le plus grand rectangle d'abord. Règle pure. */
public final class Walls {

    public static final int WIDTH = 5, HEIGHT = 3;

    /** @param u vers la droite de qui regarde, @param v vers le haut */
    public record Tile(int u, int v) {}

    /** Coin en bas à gauche, et taille. */
    public record Rect(int u, int v, int w, int h) {
        public boolean has(Tile t) {
            return t.u >= u && t.u < u + w && t.v >= v && t.v < v + h;
        }
    }

    private Walls() {}

    public static List<Rect> split(Set<Tile> tiles) {
        List<Rect> out = new ArrayList<>();
        Set<Tile> left = new HashSet<>(tiles);
        TreeSet<Tile> order = new TreeSet<>(Comparator.comparingInt(Tile::v).thenComparingInt(Tile::u));
        order.addAll(tiles);
        while (!left.isEmpty()) {
            Rect best = null;
            for (Tile t : order) {
                int width = WIDTH;
                for (int h = 1; h <= HEIGHT && width > 0; h++) {
                    int w = 0;
                    while (w < width && left.contains(new Tile(t.u + w, t.v + h - 1))) {
                        w++;
                    }
                    width = w;
                    if (w > 0 && (best == null || w * h > best.w * best.h)) {
                        best = new Rect(t.u, t.v, w, h);
                    }
                }
            }
            Rect done = best;
            left.removeIf(done::has);
            order.removeIf(done::has);
            out.add(done);
        }
        return out;
    }
}
