package fr.eriniumgroup.skyzer.schem.terrain;

/** Grille de hauteurs naturelles {@code int[w][l]} d'origine monde ({@code minX}, {@code minZ}). */
public final class HeightGrid {

    private final int minX, minZ, width, length;
    private final int[][] heights;

    public HeightGrid(int minX, int minZ, int[][] heights) {
        this.minX = minX;
        this.minZ = minZ;
        this.heights = heights;
        this.width = heights.length;
        this.length = width == 0 ? 0 : heights[0].length;
    }

    public int minX() { return minX; }
    public int minZ() { return minZ; }
    public int width() { return width; }
    public int length() { return length; }

    /** Hauteur à la position MONDE (x, z). */
    public int at(int x, int z) {
        return heights[x - minX][z - minZ];
    }

    /** Hauteur à l'indice local. */
    public int local(int lx, int lz) {
        return heights[lx][lz];
    }

    public boolean inside(int x, int z) {
        return x >= minX && z >= minZ && x < minX + width && z < minZ + length;
    }
}
