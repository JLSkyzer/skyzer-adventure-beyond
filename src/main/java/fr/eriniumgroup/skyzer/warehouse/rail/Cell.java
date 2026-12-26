package fr.eriniumgroup.skyzer.warehouse.rail;

/** Une case de rail. Directions : 0 sud, 1 ouest, 2 nord, 3 est, comme les données 2D de Minecraft ; lacet = 90° × direction. */
public record Cell(int x, int y, int z) {

    private static final int[] DX = {0, -1, 0, 1};
    private static final int[] DZ = {1, 0, -1, 0};

    public Cell step(int dir) {
        return new Cell(x + DX[dir], y, z + DZ[dir]);
    }

    public Cell up(int n) {
        return new Cell(x, y + n, z);
    }

    /** Direction vers une case voisine, ou -1. */
    public int dirTo(Cell o) {
        for (int d = 0; d < 4; d++) {
            if (step(d).equals(o)) {
                return d;
            }
        }
        return -1;
    }
}
