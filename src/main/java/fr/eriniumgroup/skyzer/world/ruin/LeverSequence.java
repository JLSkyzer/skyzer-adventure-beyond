package fr.eriniumgroup.skyzer.world.ruin;

/**
 * Énigme des trois leviers d'un socle (logique pure). Faces : bit 0 = gauche, bit 1 = face, bit 2 = droite. Le code
 * (1 à 6) désigne l'ordre attendu ; une erreur bloque l'énigme jusqu'à ce que les trois leviers soient rebaissés.
 */
public final class LeverSequence {

    /** Même ordre que {@code CODES} dans {@code ruines_gen.py} (nombre de bougies sous chaque levier). */
    private static final int[][] ORDERS = {
            {0, 1, 2}, {0, 2, 1}, {1, 0, 2}, {1, 2, 0}, {2, 0, 1}, {2, 1, 0}};

    public static final int MAX_CODE = 6;
    private static final int FAILED = -1;

    /** @param pressed leviers actuellement tirés ; @param progress nombre de bons leviers, ou -1 après une erreur. */
    public record State(int pressed, int progress) {
        public static final State IDLE = new State(0, 0);
    }

    /** @param solved vrai une seule fois, au moment où le dernier bon levier est tiré. */
    public record Step(State state, boolean solved) {}

    private LeverSequence() {}

    public static Step update(int code, State before, int mask) {
        int now = mask & 7;
        if (code < 1 || code > MAX_CODE || now == 0) {
            return new Step(new State(now, 0), false);
        }
        int[] order = ORDERS[code - 1];
        int progress = before.progress();
        int fresh = now & ~before.pressed();
        // un levier rebaissé en cours de route fait aussi repartir de zéro
        if ((before.pressed() & ~now) != 0 && progress != order.length) {
            progress = FAILED;
        }
        // deux leviers d'un coup (bloc de redstone, commande) ne valent pas une séquence
        if (Integer.bitCount(fresh) > 1) {
            progress = FAILED;
        }
        boolean solved = false;
        for (int side = 0; side < 3; side++) {
            if ((fresh & (1 << side)) == 0 || progress == FAILED) {
                continue;
            }
            if (progress >= 0 && progress < order.length && order[progress] == side) {
                progress++;
                solved = progress == order.length;
            } else {
                progress = FAILED;
            }
        }
        return new Step(new State(now, progress), solved);
    }
}
