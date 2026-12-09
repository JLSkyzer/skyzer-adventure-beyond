package fr.eriniumgroup.skyzer.messenger;

/**
 * Capacités d'un terminal (M5 les fait évoluer par les améliorations) : nombre de Messagers, piles par voyage,
 * multiplicateur de vitesse, pourcentage du supplément de durée inter-dimension.
 */
public record TerminalCaps(int messengers, int cargoStacks, double speedMultiplier, int interDimPercent) {

    /** Valeurs de base du plan (soute de 9 piles). */
    public static final TerminalCaps BASE = new TerminalCaps(1, 9, 1.0, 100);

    /** Valeurs de base, soute lue dans la configuration. */
    public static TerminalCaps base() {
        return new TerminalCaps(1, MessengerConfig.baseCargoStacks(), 1.0, 100);
    }
}
