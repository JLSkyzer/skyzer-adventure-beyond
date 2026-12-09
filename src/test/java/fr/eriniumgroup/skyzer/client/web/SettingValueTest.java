package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonNull;
import com.google.gson.JsonPrimitive;
import fr.eriniumgroup.skyzer.client.web.settings.ClientSetting.Kind;
import fr.eriniumgroup.skyzer.client.web.settings.SettingValue;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettingValueTest {

    @Test
    void booleen() {
        assertEquals(true, SettingValue.parse(Kind.BOOL, 0, 1, 0, new JsonPrimitive(true)).orElseThrow());
        assertTrue(SettingValue.parse(Kind.BOOL, 0, 1, 0, new JsonPrimitive(1)).isEmpty());
        assertTrue(SettingValue.parse(Kind.BOOL, 0, 1, 0, new JsonPrimitive("true")).isEmpty());
        assertTrue(SettingValue.parse(Kind.BOOL, 0, 1, 0, JsonNull.INSTANCE).isEmpty());
    }

    @Test
    void bornes() {
        assertEquals(1.0, (double) SettingValue.parse(Kind.DOUBLE, 0.5, 2.0, 0.05, new JsonPrimitive(1.0)).orElseThrow(), 1e-9);
        for (Object bad : new Object[]{0.49, 2.01, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertTrue(SettingValue.parse(Kind.DOUBLE, 0.5, 2.0, 0.05, new JsonPrimitive((Number) bad)).isEmpty(), "" + bad);
        }
        assertTrue(SettingValue.parse(Kind.DOUBLE, 0.5, 2.0, 0.05, new JsonPrimitive("1.0")).isEmpty());
    }

    @Test
    void arrondiAuPas() {
        assertEquals(1.05, (double) SettingValue.parse(Kind.DOUBLE, 0.5, 2.0, 0.05, new JsonPrimitive(1.03)).orElseThrow(), 1e-9);
        assertEquals(1.0, (double) SettingValue.parse(Kind.DOUBLE, 0.5, 2.0, 0.05, new JsonPrimitive(1.02)).orElseThrow(), 1e-9);
    }
}
