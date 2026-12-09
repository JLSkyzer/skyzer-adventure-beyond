package fr.eriniumgroup.skyzer.schem.terrain;

import java.util.List;

/** Plan de la couronne : hauteur cible de chaque colonne de la grille (indices locaux). */
public final class RingPlan {

    private final int[][] target;
    private final boolean[][] ring, footprint;
    private final List<int[]> violations;

    RingPlan(int[][] target, boolean[][] ring, boolean[][] footprint, List<int[]> violations) {
        this.target = target;
        this.ring = ring;
        this.footprint = footprint;
        this.violations = List.copyOf(violations);
    }

    /** Hauteur finale de la colonne : base sous l'emprise, cible dans la couronne, naturelle au-delà. */
    public int target(int lx, int lz) {
        return target[lx][lz];
    }

    public boolean inRing(int lx, int lz) {
        return ring[lx][lz];
    }

    public boolean inFootprint(int lx, int lz) {
        return footprint[lx][lz];
    }

    /** Colonnes du bord extérieur où le raccord reste plus raide qu'une marche. */
    public List<int[]> violations() {
        return violations;
    }
}
