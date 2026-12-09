package fr.eriniumgroup.skyzer.web;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WebJsonMergePatchTest {

    private static JsonElement j(String s) {
        return JsonParser.parseString(s);
    }

    private static void check(String target, String patch, String expected) {
        assertEquals(j(expected), WebJsonMergePatch.apply(j(target), j(patch)));
    }

    @Test
    void fusion() {
        check("{\"a\":\"b\",\"c\":{\"d\":\"e\"}}", "{\"c\":{\"f\":\"g\"}}", "{\"a\":\"b\",\"c\":{\"d\":\"e\",\"f\":\"g\"}}");
    }

    @Test
    void suppressionParNull() {
        check("{\"a\":\"b\",\"c\":1}", "{\"a\":null}", "{\"c\":1}");
        check("{\"c\":1}", "{\"x\":null}", "{\"c\":1}");
    }

    @Test
    void tableauxRemplaces() {
        check("{\"a\":[1,2]}", "{\"a\":[3]}", "{\"a\":[3]}");
        check("{\"a\":[{\"b\":\"c\"}]}", "{\"a\":[1]}", "{\"a\":[1]}");
    }

    @Test
    void patchNonObjetRemplaceTout() {
        check("{\"a\":\"b\"}", "[\"c\"]", "[\"c\"]");
        assertEquals(JsonNull.INSTANCE, WebJsonMergePatch.apply(j("{\"a\":\"foo\"}"), JsonNull.INSTANCE));
    }

    @Test
    void cibleNonObjet() {
        check("[\"a\"]", "{\"a\":\"b\"}", "{\"a\":\"b\"}");
    }

    @Test
    void entreesInchangees() {
        JsonElement target = j("{\"a\":{\"b\":1}}");
        JsonElement patch = j("{\"a\":{\"b\":null,\"c\":2}}");
        JsonElement t0 = target.deepCopy();
        JsonElement p0 = patch.deepCopy();
        WebJsonMergePatch.apply(target, patch);
        assertEquals(t0, target);
        assertEquals(p0, patch);
    }
}
