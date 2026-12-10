package fr.eriniumgroup.skyzer.chronicles;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LocalizedTextTest {

    private static LocalizedText decode(String json) {
        return LocalizedText.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).result().orElseThrow();
    }

    @Test
    void chaineSeuleEstUneCle() {
        assertEquals(Optional.of("skyzer_beyond.chronicles.demo"), decode("\"skyzer_beyond.chronicles.demo\"").key());
    }

    @Test
    void objetBilingueResoutLaLocale() {
        LocalizedText t = decode("{\"fr_fr\":\"Éveil\",\"en_us\":\"Awakening\"}");
        assertEquals("Éveil", t.resolve("fr_fr"));
        assertEquals("Awakening", t.resolve("de_de"));
    }

    @Test
    void signeDeSectionRetire() {
        assertEquals("ab", LocalizedText.literal("a§b", "a§b").toComponent("fr_fr").getString());
    }

    @Test
    void allerRetourJson() {
        LocalizedText t = LocalizedText.literal("Éveil", "Awakening");
        assertEquals(t, decode(t.toJson().toString()));
    }
}
