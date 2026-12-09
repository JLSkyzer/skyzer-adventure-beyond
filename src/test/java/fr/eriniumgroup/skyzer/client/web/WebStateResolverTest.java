package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WebStateResolverTest {

    private static JsonElement j(String s) {
        return JsonParser.parseString(s);
    }

    private static JsonElement resolve(JsonElement in) {
        return WebStateResolver.resolve(in, item -> {
            JsonObject o = new JsonObject();
            o.addProperty("icon", "I:" + item.get("id").getAsString());
            return o;
        }, text -> "T");
    }

    @Test
    void remplaceLesObjetsEtTextes() {
        assertEquals(j("{\"a\":[{\"icon\":\"I:x:y\"}],\"b\":\"T\"}"),
                resolve(j("{\"a\":[{\"$item\":{\"id\":\"x:y\"}}],\"b\":{\"$text\":{}}}")));
    }

    @Test
    void laisseLesObjetsMixtes() {
        JsonElement mixte = j("{\"$item\":{\"id\":\"x:y\"},\"autre\":1}");
        assertEquals(mixte, resolve(mixte));
    }

    @Test
    void neModifiePasLEntree() {
        JsonElement in = j("{\"a\":[{\"$item\":{\"id\":\"x:y\"}}]}");
        JsonElement copy = in.deepCopy();
        resolve(in);
        assertEquals(copy, in);
    }

    @Test
    void profondeurBornee() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 70; i++) {
            sb.append("{\"a\":");
        }
        sb.append("1").append("}".repeat(70));
        JsonElement deep = j(sb.toString());
        assertThrows(IllegalArgumentException.class, () -> resolve(deep));
    }

    @Test
    void conserveLesNull() {
        assertEquals(j("{\"a\":null,\"b\":{\"icon\":\"I:x:y\"}}"),
                resolve(j("{\"a\":null,\"b\":{\"$item\":{\"id\":\"x:y\"}}}")));
    }
}
