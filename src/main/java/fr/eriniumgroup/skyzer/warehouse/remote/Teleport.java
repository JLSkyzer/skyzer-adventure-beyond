package fr.eriniumgroup.skyzer.warehouse.remote;

/** Ce que coûte un envoi (S9.3), payé par le Terminal distant à l'aller comme au retour. */
public final class Teleport {

    /** Énergie d'une pile pleine, et ce prix multiplié vers une autre dimension. */
    public static final long PER_STACK = 50_000;
    public static final int FAR = 4;

    private Teleport() {}

    /** Une pile entamée paie sa part, arrondie au-dessus ; un objet qui ne s'empile pas vaut une pile. */
    public static long cost(long items, int maxStack, boolean sameDimension) {
        if (items <= 0) {
            return 0;
        }
        long per = sameDimension ? PER_STACK : PER_STACK * FAR;
        return (items * per + maxStack - 1) / maxStack;
    }
}
