package fr.eriniumgroup.skyzer.codex;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CodexCollectionCodecTest {

    private static String resource(String path) {
        try (InputStream in = CodexCollectionCodecTest.class.getResourceAsStream(path)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(path, e);
        }
    }

    private static final String DEMO = "/defaults/skyzer_beyond/codex/archives_skyzer.json";

    private static CodexCollection decode(JsonObject json) {
        return CodexCollection.parse(json, "archives_skyzer");
    }

    private static JsonObject demo(Consumer<JsonObject> rewards) {
        JsonObject json = JsonParser.parseString(resource(DEMO)).getAsJsonObject();
        rewards.accept(json.getAsJsonObject("rewards"));
        return json;
    }

    @Test
    void demoValide() {
        CodexCollection c = decode(demo(r -> { }));
        assertEquals(5, c.fragments().size());
        assertEquals(5000, c.eclats());
        assertEquals(Optional.of("archiviste_skyzer"), c.titleReward());
        assertEquals(CodexTheme.ETOILES, c.theme());
    }

    @Test
    void demoListeeDansIndex() {
        assertTrue(List.of(resource("/defaults/skyzer_beyond/index.txt").split("\\R"))
                .containsAll(List.of("codex/archives_skyzer.json", "codex_loot.json", "daily_rewards.json")));
    }

    @Test
    void quatreFamillesExigees() {
        assertThrows(IllegalArgumentException.class, () -> decode(demo(r -> r.remove("lore_pages"))));
        assertThrows(IllegalArgumentException.class, () -> decode(demo(r -> r.remove("plan"))));
        assertThrows(IllegalArgumentException.class, () -> decode(demo(r -> r.remove("title"))));
        assertThrows(IllegalArgumentException.class, () -> decode(demo(r -> {
            r.addProperty("eclats", 0);
            r.addProperty("xp", 0);
        })));
    }

    @Test
    void themeInconnuRefuse() {
        JsonObject json = demo(r -> { });
        json.addProperty("theme", "ombre");
        assertThrows(IllegalArgumentException.class, () -> decode(json));
    }

    @Test
    void champInconnuEtNomDeFichierRefuses() {
        assertThrows(IllegalArgumentException.class, () -> decode(demo(r -> r.addProperty("titre", "x"))));
        assertThrows(IllegalArgumentException.class, () -> CodexCollection.parse(demo(r -> { }), "autre"));
    }
}
