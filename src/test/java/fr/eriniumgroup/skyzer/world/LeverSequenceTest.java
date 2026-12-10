package fr.eriniumgroup.skyzer.world;

import fr.eriniumgroup.skyzer.world.ruin.LeverSequence;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LeverSequenceTest {

    private static final int LEFT = 1, FRONT = 2, RIGHT = 4;

    /** Nombre de résolutions en tirant les leviers l'un après l'autre. */
    private static int tirer(int code, int... masks) {
        LeverSequence.State state = LeverSequence.State.IDLE;
        int solved = 0;
        for (int mask : masks) {
            LeverSequence.Step step = LeverSequence.update(code, state, mask);
            state = step.state();
            solved += step.solved() ? 1 : 0;
        }
        return solved;
    }

    @Test
    void leBonOrdreResoutUneSeuleFois() {
        // code 3 : face, gauche, droite
        assertEquals(1, tirer(3, FRONT, FRONT | LEFT, FRONT | LEFT | RIGHT));
        assertEquals(1, tirer(3, FRONT, FRONT | LEFT, 7, 7, 7));
    }

    @Test
    void uneErreurExigeDeToutRebaisser() {
        assertEquals(0, tirer(3, LEFT, LEFT | FRONT, 7));
        // après l'erreur, corriger sans tout rebaisser ne suffit pas
        assertEquals(0, tirer(3, LEFT, 0, LEFT, FRONT | LEFT, 7));
        assertEquals(1, tirer(3, LEFT, 0, FRONT, FRONT | LEFT, 7));
        // rebaisser un levier en route compte comme une erreur
        assertEquals(0, tirer(3, FRONT, FRONT | LEFT, LEFT, LEFT | FRONT, 7));
    }

    @Test
    void tirerTroisLeviersAuHasardNeSuffitPas() {
        for (int code = 1; code <= LeverSequence.MAX_CODE; code++) {
            List<int[]> orders = new ArrayList<>();
            for (int[] o : new int[][]{{1, 2, 4}, {1, 4, 2}, {2, 1, 4}, {2, 4, 1}, {4, 1, 2}, {4, 2, 1}}) {
                if (tirer(code, o[0], o[0] | o[1], 7) == 1) {
                    orders.add(o);
                }
            }
            assertEquals(1, orders.size(), "un seul ordre pour le code " + code);
        }
    }

    @Test
    void unCodeHorsBornesNeResoutRien() {
        assertEquals(0, tirer(0, 1, 3, 7));
        assertEquals(0, tirer(7, 1, 3, 7));
    }
}
