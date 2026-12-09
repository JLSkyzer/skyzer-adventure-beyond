package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WebScriptTest {

    @Test
    void appelSimple() {
        JsonObject o = JsonParser.parseString("{\"n\":1}").getAsJsonObject();
        assertEquals("Kit._state({\"n\":1})", WebScript.call("Kit._state", o));
    }

    @Test
    void echappeLeHtml() {
        String s = WebScript.call("Kit._state", new JsonPrimitive("</script><img src=x onerror=alert(1)>"));
        assertFalse(s.contains("<"));
        assertFalse(s.contains(">"));
    }

    @Test
    void echappeLesSeparateursDeLigne() {
        String ls = String.valueOf((char) 0x2028);
        String ps = String.valueOf((char) 0x2029);
        String s = WebScript.call("f", new JsonPrimitive(ls + ps));
        assertFalse(s.contains(ls) || s.contains(ps));
        assertTrue(s.contains("\\u2028\\u2029"));
    }

    @Test
    void refuseUnNomDeFonctionInvalide() {
        assertThrows(IllegalArgumentException.class, () -> WebScript.call("alert(1);x"));
    }
}
