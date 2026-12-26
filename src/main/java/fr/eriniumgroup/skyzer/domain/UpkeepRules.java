package fr.eriniumgroup.skyzer.domain;

/** Règles pures de l'entretien (E4.4). Le temps est celui de l'horloge des Domaines : il s'arrête avec le serveur. */
public final class UpkeepRules {

    public static final long DAY = 86_400_000L;
    public static final long WEEK = 7 * DAY;
    /** Trois mois d'avance au plus. */
    public static final int AHEAD_WEEKS = 13;

    /** Où en est le paiement ; chaque étape garde les effets de la précédente. */
    public enum Stage {
        PAID,
        /** De 0 à 7 jours de retard : rien ne change. */
        WARNED,
        /** Améliorations suspendues, extension bloquée. */
        SUSPENDED,
        /** Après 21 jours : un chunk acheté libéré par jour. */
        SHRINKING
    }

    private UpkeepRules() {}

    public static Stage stage(long clock, long paidUntil) {
        long late = clock - paidUntil;
        return late < 0 ? Stage.PAID : late < WEEK ? Stage.WARNED : late < 3 * WEEK ? Stage.SUSPENDED : Stage.SHRINKING;
    }

    /** Le noyau est gratuit. */
    public static long weekly(int bought, long perChunk) {
        return Math.max(0, bought) * Math.max(0, perChunk);
    }

    /**
     * Nouveau temps payé quand la surface change : l'avance garde sa valeur en Éclats, la semaine en cours ne bouge pas.
     *
     * @param remaining temps encore payé
     */
    public static long rescale(long remaining, int before, int after) {
        if (remaining <= WEEK || before <= 0 || after <= 0) {
            return remaining;
        }
        return Math.min(AHEAD_WEEKS * WEEK, WEEK + Math.round((remaining - WEEK) * (double) before / after));
    }

    /** Semaines que l'on peut encore payer d'avance. */
    public static int payable(long clock, long paidUntil) {
        return (int) Math.max(0, Math.min(AHEAD_WEEKS, Math.floorDiv(clock + AHEAD_WEEKS * WEEK - paidUntil, WEEK)));
    }
}
