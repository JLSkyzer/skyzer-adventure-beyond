package fr.eriniumgroup.skyzer.relic;

/** Calculs purs des reliques. */
public final class RelicMath {

    private RelicMath() {}

    /** Dégâts renvoyés par l'Épine : une part des dégâts reçus, plafonnée par coup. */
    public static float thornsReturn(float received, double share, double max) {
        return (float) Math.max(0, Math.min(received * share, max));
    }

    /** Air consommé ce tick quand la consommation est multipliée par {@code factor}, arrondi réparti dans le temps. */
    public static int breathConsumed(int amount, double factor, long tick) {
        return (int) (Math.floor((tick + 1) * amount * factor) - Math.floor(tick * amount * factor));
    }

    /** Expérience en plus pour {@code value} points, le reste tiré au sort avec {@code roll} dans [0, 1[. */
    public static int bonusXp(int value, double bonus, double roll) {
        double extra = value * bonus;
        int whole = (int) extra;
        return roll < extra - whole ? whole + 1 : whole;
    }
}
