package fr.eriniumgroup.skyzer.web;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WebProtocolTest {

    @Test
    void nomsDEcran() {
        assertTrue(WebProtocol.validScreen("comptoir"));
        assertTrue(WebProtocol.validScreen("webtest_hybrid"));
        assertFalse(WebProtocol.validScreen(""));
        assertFalse(WebProtocol.validScreen("Comptoir"));
        assertFalse(WebProtocol.validScreen("a/b"));
        assertFalse(WebProtocol.validScreen("a".repeat(33)));
    }

    @Test
    void nomsDAction() {
        assertTrue(WebProtocol.validAction("buy"));
        assertTrue(WebProtocol.validAction("kit:close"));
        assertTrue(WebProtocol.validAction("page.next"));
        assertFalse(WebProtocol.validAction("BUY"));
        assertFalse(WebProtocol.validAction("a b"));
        assertFalse(WebProtocol.validAction(""));
    }

    @Test
    void jsonStrict() {
        assertTrue(WebProtocol.parseObject("{\"a\":1}", 100).isPresent());
        assertTrue(WebProtocol.parseObject("[1]", 100).isEmpty());
        assertTrue(WebProtocol.parseObject("{\"a\":1} x", 100).isEmpty());
        assertTrue(WebProtocol.parseObject("{a:1}", 100).isEmpty());
        assertTrue(WebProtocol.parseObject("{\"a\":\"" + "x".repeat(32_769) + "\"}", WebProtocol.MAX_ACTION_CHARS).isEmpty());
        assertTrue(WebProtocol.parseObject(nested(64), 100_000).isPresent());
        assertTrue(WebProtocol.parseObject(nested(65), 100_000).isEmpty());
    }

    private static String nested(int levels) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < levels - 1; i++) {
            sb.append("{\"a\":");
        }
        sb.append("{}");
        sb.append("}".repeat(levels - 1));
        return sb.toString();
    }

    @Test
    void prefixesDesEcrans() {
        assertEquals(List.of("skyzer_beyond.web.kit.", "skyzer_beyond.web.book.", "skyzer_beyond.book."),
                WebScreens.prefixesFor("book", List.of("skyzer_beyond.book.", "skyzer_beyond.web.kit.")));
        assertThrows(IllegalArgumentException.class, () -> WebScreens.declare("x_test", "skyzer_beyond.book"));
        assertThrows(IllegalArgumentException.class, () -> WebScreens.declare("x_test", "minecraft.x."));
        assertThrows(IllegalArgumentException.class, () -> WebScreens.declare("x_test", "skyzer_beyond."));
        WebScreens.declare("y_test", "skyzer_beyond.a.");
        WebScreens.declare("y_test", "skyzer_beyond.b.");
        List<String> p = WebScreens.i18nPrefixes("y_test");
        assertTrue(p.contains("skyzer_beyond.a.") && p.contains("skyzer_beyond.b."));
        assertTrue(WebScreens.isDeclared("y_test"));
    }
}
