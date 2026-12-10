package fr.eriniumgroup.skyzer.world.guardian;

/** Phase d'un combat d'après la fraction de vie restante. */
public final class GuardianPhases {

    private GuardianPhases() {}

    /** 0 = première phase ; une de plus par seuil atteint (seuils en ordre décroissant, atteint inclus). */
    public static int phaseFor(float hpFraction, float[] thresholdsDescending) {
        int phase = 0;
        for (float t : thresholdsDescending) {
            if (hpFraction <= t) {
                phase++;
            }
        }
        return phase;
    }
}
