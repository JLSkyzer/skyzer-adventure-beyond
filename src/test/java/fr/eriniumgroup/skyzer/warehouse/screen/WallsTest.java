package fr.eriniumgroup.skyzer.warehouse.screen;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WallsTest {

    private static Set<Walls.Tile> area(int u, int v, int w, int h) {
        Set<Walls.Tile> s = new HashSet<>();
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < h; j++) {
                s.add(new Walls.Tile(u + i, v + j));
            }
        }
        return s;
    }

    @Test
    void unSeulGrandEcran() {
        assertEquals(List.of(new Walls.Rect(-2, 60, 5, 3)), Walls.split(area(-2, 60, 5, 3)));
    }

    @Test
    void unBlocRetireLeCoupe() {
        Set<Walls.Tile> s = area(0, 0, 5, 3);
        s.remove(new Walls.Tile(2, 1));
        List<Walls.Rect> r = Walls.split(s);
        assertEquals(14, r.stream().mapToInt(x -> x.w() * x.h()).sum(), "aucun bloc oublié ni compté deux fois");
        assertEquals(6, r.get(0).w() * r.get(0).h());
    }

    @Test
    void deuxTaillesColleesNeSeMelangentPas() {
        Set<Walls.Tile> s = area(0, 0, 3, 3);
        s.addAll(area(3, 0, 2, 1));
        assertEquals(List.of(new Walls.Rect(0, 0, 3, 3), new Walls.Rect(3, 0, 2, 1)), Walls.split(s));
    }

    @Test
    void unTresGrandMur() {
        List<Walls.Rect> r = Walls.split(area(0, 0, 15, 15));
        assertEquals(225, r.stream().mapToInt(x -> x.w() * x.h()).sum());
        assertEquals(15, r.size());
    }
}
