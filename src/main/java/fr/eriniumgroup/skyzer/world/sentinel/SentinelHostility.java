package fr.eriniumgroup.skyzer.world.sentinel;

/** Règle d'hostilité (logique pure) : neutres tant qu'on ne pille pas et qu'on ne les frappe pas. */
public final class SentinelHostility {

    public static final double RANGE = 16;
    public static final double ALERT_RANGE = 32;

    private SentinelHostility() {}

    /** L'alerte d'une Ruine n'élargit que la portée : elle ne rend personne coupable. */
    public static boolean shouldTarget(boolean isPillager, boolean alertActive, boolean attackedBySelf,
                                       boolean creativeOrSpectator) {
        return !creativeOrSpectator && (isPillager || attackedBySelf);
    }

    public static double range(boolean alertActive) {
        return alertActive ? ALERT_RANGE : RANGE;
    }

    /** Portée contre un joueur donné : qui l'a frappée reste ciblable aussi loin qu'en alerte. */
    public static double range(boolean alertActive, boolean attackedBySelf) {
        return range(alertActive || attackedBySelf);
    }
}
