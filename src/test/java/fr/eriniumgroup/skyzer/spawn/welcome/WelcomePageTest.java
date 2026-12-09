package fr.eriniumgroup.skyzer.spawn.welcome;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WelcomePageTest {

    private static final String OK = "{\"title\":\"T\",\"sections\":[{\"id\":\"rules\",\"title\":\"R\",\"body\":\"b\"}],\"links\":[{\"label\":\"L\",\"url\":\"https://exemple.fr\"}]}";

    @Test
    void lectureEtAllerRetour() {
        var p = WelcomePage.parse(OK).orElseThrow();
        assertEquals("T", p.title());
        assertEquals(1, p.sections().size());
        assertEquals(p, WelcomePage.parse(p.toJson()).orElseThrow());
    }

    @Test
    void lienJavascriptRefuse() {
        assertTrue(WelcomePage.parse(OK.replace("https://exemple.fr", "javascript:alert(1)")).isEmpty());
    }

    @Test
    void jsonInvalideOuTropGros() {
        assertTrue(WelcomePage.parse("{pas du json").isEmpty());
        assertTrue(WelcomePage.parse("{\"title\":\"" + "x".repeat(5_000) + "\"}").isEmpty());
        assertTrue(WelcomePage.parse("{\"title\":\"" + "x".repeat(40_000) + "\"}").isEmpty());
    }
}
