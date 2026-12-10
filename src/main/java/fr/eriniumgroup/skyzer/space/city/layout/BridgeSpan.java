package fr.eriniumgroup.skyzer.space.city.layout;

/** Un pont droit, aligné sur un axe, du bord du Palais au bord d'un quartier. */
public record BridgeSpan(String id, int x1, int z1, int x2, int z2, int y, int halfWidth) {

    public int minX() {
        return Math.min(x1, x2) - (x1 == x2 ? halfWidth : 0);
    }

    public int maxX() {
        return Math.max(x1, x2) + (x1 == x2 ? halfWidth : 0);
    }

    public int minZ() {
        return Math.min(z1, z2) - (z1 == z2 ? halfWidth : 0);
    }

    public int maxZ() {
        return Math.max(z1, z2) + (z1 == z2 ? halfWidth : 0);
    }

    public boolean contains(int x, int y, int z) {
        return y == this.y && x >= minX() && x <= maxX() && z >= minZ() && z <= maxZ();
    }

    /** Les deux derniers blocs de chaque bout portent les ancres. */
    public boolean isAnchorEnd(int x, int z) {
        if (!contains(x, y, z)) {
            return false;
        }
        if (x1 == x2) {
            return Math.abs(z - z1) < 2 || Math.abs(z - z2) < 2;
        }
        return Math.abs(x - x1) < 2 || Math.abs(x - x2) < 2;
    }
}
