package fr.eriniumgroup.skyzer.client.web;

import fr.eriniumgroup.skyzer.web.WebScreens;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class WebI18nTest {

    private static final Map<String, String> EN = Map.of(
            "skyzer_beyond.web.kit.close", "Close",
            "skyzer_beyond.web.webtest.title", "Demo",
            "skyzer_beyond.web.comptoir.x", "Shop",
            "skyzer_beyond.book.tab.chronicles", "Chronicles",
            "skyzer_beyond.contracts.ui.x", "Contracts");
    private static final Map<String, String> FR = Map.of(
            "skyzer_beyond.web.kit.close", "Fermer",
            "skyzer_beyond.web.webtest.title", "Démo");

    @Test
    void prefixesFiltres() {
        Map<String, String> m = WebI18n.select(EN, FR, WebScreens.prefixesFor("webtest", List.of()));
        assertTrue(m.containsKey("skyzer_beyond.web.kit.close"));
        assertFalse(m.containsKey("skyzer_beyond.web.comptoir.x"));
    }

    @Test
    void prefixesDeclaresEnvoyes() {
        Map<String, String> m = WebI18n.select(EN, FR, WebScreens.prefixesFor("book", List.of("skyzer_beyond.book.")));
        assertTrue(m.containsKey("skyzer_beyond.book.tab.chronicles"));
        assertTrue(m.containsKey("skyzer_beyond.web.kit.close"));
        assertFalse(m.containsKey("skyzer_beyond.contracts.ui.x"));
    }

    @Test
    void repliSurLAnglais() {
        Map<String, String> m = WebI18n.select(EN, FR, WebScreens.prefixesFor("book", List.of("skyzer_beyond.book.")));
        assertEquals("Chronicles", m.get("skyzer_beyond.book.tab.chronicles"));
    }

    @Test
    void langueCouranteDAbord() {
        Map<String, String> m = WebI18n.select(EN, FR, WebScreens.prefixesFor("webtest", List.of()));
        assertEquals("Fermer", m.get("skyzer_beyond.web.kit.close"));
        assertEquals("Démo", m.get("skyzer_beyond.web.webtest.title"));
    }
}
