package fr.eriniumgroup.skyzer.client.screens.title;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TitleLogicTest {

    @Test
    void liensValides() {
        List<TitleLinks.Link> links = TitleLinks.parse(
                List.of("skyzer_beyond.screens.title.link.discord|https://discord.gg/x"));
        assertEquals(1, links.size());
        assertEquals("https://discord.gg/x", links.get(0).url());
    }

    @Test
    void schemasRefusesEtLignesMalFormees() {
        assertTrue(TitleLinks.parse(List.of("a|javascript:alert(1)", "b|file:///c:/", "c|mod://x", "sans-barre",
                "|https://x.test", "d|https://exa mple")).isEmpty());
    }

    @Test
    void auPlusSixLiens() {
        assertEquals(TitleLinks.MAX, TitleLinks.parse(java.util.Collections.nCopies(10, "a|https://x.test")).size());
    }

    @Test
    void resteNatifAvantPeinture() {
        assertEquals(TitleTransition.Stage.NATIVE, new TitleTransition(0).stage(5000, false, true));
    }

    @Test
    void fonduApresPeinture() {
        TitleTransition t = new TitleTransition(0);
        assertEquals(TitleTransition.Stage.CROSSFADE, t.stage(1000, true, true));
        assertEquals(TitleTransition.Stage.CROSSFADE, t.stage(1150, true, true));
        assertEquals(0.5f, t.pageAlpha(1150), 1e-6);
        assertEquals(TitleTransition.Stage.PAGE, t.stage(1300, true, true));
    }

    @Test
    void abandon() {
        assertEquals(TitleTransition.Stage.UNAVAILABLE, new TitleTransition(0).stage(10_001, false, true));
        assertEquals(TitleTransition.Stage.UNAVAILABLE, new TitleTransition(0).stage(0, false, false));
    }
}
