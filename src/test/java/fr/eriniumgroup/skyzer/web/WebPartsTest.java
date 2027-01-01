package fr.eriniumgroup.skyzer.web;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebPartsTest {

    private static String join(List<String> parts) {
        WebParts w = new WebParts();
        for (int i = 0; i < parts.size() - 1; i++) {
            w.add(i == 0, parts.get(i));
        }
        return w.join(parts.get(parts.size() - 1)).orElseThrow();
    }

    @Test void unTexteCourtTientEnUnMorceau() {
        assertEquals(List.of("abc"), WebParts.split("abc", 3));
        assertEquals(List.of(""), WebParts.split("", 3));
    }

    @Test void riennEstPerduNiCoupeEnDeux() {
        String text = "été 🎉".repeat(500);
        for (int max = 2; max < 40; max++) {
            List<String> parts = WebParts.split(text, max);
            for (String p : parts) {
                assertTrue(p.length() <= max && !Character.isHighSurrogate(p.charAt(p.length() - 1)));
            }
            assertEquals(text, join(parts));
        }
    }

    @Test void unEnvoiInterrompuNeSalitPasLeSuivant() {
        WebParts w = new WebParts();
        w.add(true, "perdu");
        w.add(true, "a");
        assertEquals("ab", w.join("b").orElseThrow());
        assertEquals("seul", w.join("seul").orElseThrow());
    }

    @Test void unEnvoiSansFinEstRefuse() {
        WebParts w = new WebParts();
        String big = "x".repeat(WebProtocol.MAX_STATE_CHARS);
        for (int i = 0; i < 70; i++) {
            w.add(i == 0, big);
        }
        assertTrue(w.join("fin").isEmpty());
        assertEquals("ok", w.join("ok").orElseThrow());
    }

    private static JsonObject json(String s) {
        return JsonParser.parseString(s).getAsJsonObject();
    }

    @Test void laPageGardeCeQuiNEstPasRenvoye() {
        JsonObject next = json("{\"a\":2,\"_keep\":[\"index\",\"absent\"]}");
        WebJsonMergePatch.keep(json("{\"a\":1,\"b\":1,\"index\":{\"q\":1}}"), next);
        assertEquals(json("{\"a\":2,\"index\":{\"q\":1}}"), next);
    }

    @Test void laDifferenceSurPlaceVautLAutre() {
        String target = "{\"a\":{\"b\":1,\"c\":{\"d\":2}},\"e\":[1],\"f\":3}", patch = "{\"a\":{\"b\":null,\"c\":{\"x\":null,\"y\":{\"z\":null,\"k\":1}}},\"e\":{\"n\":null,\"m\":2},\"g\":{\"h\":null}}";
        JsonObject t = json(target), p = json(patch);
        WebJsonMergePatch.into(t, p);
        assertEquals(WebJsonMergePatch.apply(json(target), json(patch)), t);
        assertEquals(json(patch), p);
    }
}
