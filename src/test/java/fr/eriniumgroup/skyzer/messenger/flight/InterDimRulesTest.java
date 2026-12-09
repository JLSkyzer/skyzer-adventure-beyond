package fr.eriniumgroup.skyzer.messenger.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import org.junit.jupiter.api.Test;

class InterDimRulesTest {

    static final String OW = "minecraft:overworld";
    static final String NETHER = "minecraft:the_nether";

    @Test
    void forfaitParDefaut() {
        InterDimRules r = InterDimRules.parse(List.of(), 60, 500);
        assertEquals(new InterDimRule(1200, 500), r.resolve(OW, NETHER));
        assertEquals(new InterDimRule(0, 0), r.resolve(OW, OW));
    }

    @Test
    void surchargeParPaireNonOrdonnee() {
        InterDimRules r = InterDimRules.parse(List.of(OW + "|" + NETHER + "|30|200"), 60, 500);
        assertEquals(new InterDimRule(600, 200), r.resolve(NETHER, OW));
        assertEquals(new InterDimRule(600, 200), r.resolve(OW, NETHER));
        assertEquals(new InterDimRule(1200, 500), r.resolve(OW, "minecraft:the_end"));
    }

    @Test
    void ligneInvalideIgnoreeAvecAvertissement() {
        InterDimRules r = InterDimRules.parse(List.of("a|b|x|1", "pas|assez", "a|b|-3|1"), 60, 500);
        assertEquals(new InterDimRule(1200, 500), r.resolve("a", "b"));
        assertEquals(3, r.warnings().size());
        assertFalse(r.warnings().get(0).isBlank());
    }
}
