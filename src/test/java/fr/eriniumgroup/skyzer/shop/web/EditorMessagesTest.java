package fr.eriniumgroup.skyzer.shop.web;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Chaque code de message de l'éditeur a sa traduction dans les deux langues (la page les compose, aucun test de pages ne les voit). */
class EditorMessagesTest {

    private static JsonObject lang(String name) throws IOException {
        Path p = Path.of(System.getProperty("skyzer.mainResources"), "assets", "skyzer_beyond", "lang", name + ".json");
        return JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void chaqueCodeEstTraduitEnFrancaisEtEnAnglais() throws IOException {
        JsonObject fr = lang("fr_fr"), en = lang("en_us");
        for (String code : EditorMessages.CODES) {
            String key = "skyzer_beyond.shop.editor.msg." + code;
            assertTrue(fr.has(key), "absent de fr_fr : " + key);
            assertTrue(en.has(key), "absent de en_us : " + key);
        }
    }
}
