package fr.eriniumgroup.skyzer.world.fauna.census;

/** Verdict du critère 47 (pur) : le candidat ne doit ni étouffer les autres mobs, ni peser trop lourd. */
public final class CensusComparison {

    public static final double TOLERANCE = 0.9;
    public static final double MAX_SHARE = 0.10;

    public record Verdict(boolean ok, String reason) {
    }

    private CensusComparison() {}

    public static Verdict verdict(CensusReport ref1, CensusReport ref2, CensusReport candidate, String category,
                                  double tolerance, double maxShare) {
        int others = candidate.count(category, false);
        int ours = candidate.count(category, true);
        int reference = Math.min(ref1.count(category, false), ref2.count(category, false));
        if (others < tolerance * reference) {
            return new Verdict(false, category + " : " + others + " mobs des autres, moins de " + tolerance + " × "
                    + reference);
        }
        if (ours > maxShare * (ours + others)) {
            return new Verdict(false, category + " : nos mobs " + ours + " sur " + (ours + others)
                    + ", part au-dessus de " + maxShare);
        }
        return new Verdict(true, category + " : " + others + " autres, " + ours + " à nous");
    }
}
