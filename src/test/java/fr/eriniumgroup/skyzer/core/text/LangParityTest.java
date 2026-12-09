package fr.eriniumgroup.skyzer.core.text;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class LangParityTest {
    private static JsonObject lang(String name) throws IOException {
        Path dir = Path.of(System.getProperty("skyzer.mainResources"), "assets", "skyzer_beyond", "lang");
        return JsonParser.parseString(Files.readString(dir.resolve(name + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test void memesClesDansLesDeuxLangues() throws IOException {
        assertEquals(new TreeSet<>(lang("en_us").keySet()), new TreeSet<>(lang("fr_fr").keySet()));
    }

    @Test void aucuneValeurVide() throws IOException {
        for (String n : new String[]{"en_us", "fr_fr"}) {
            for (Map.Entry<String, ?> e : lang(n).asMap().entrySet()) {
                assertFalse(lang(n).get(e.getKey()).getAsString().isBlank(), n + " : " + e.getKey());
            }
        }
    }

    private static final Pattern MARK = Pattern.compile("%(\\d+\\$)?[sd]");

    private static int count(String s) {
        Matcher m = MARK.matcher(s);
        int n = 0;
        while (m.find()) n++;
        return n;
    }

    @Test void memesMarqueursDeFormat() throws IOException {
        JsonObject en = lang("en_us"), fr = lang("fr_fr");
        for (String k : en.keySet()) {
            assertEquals(count(en.get(k).getAsString()), count(fr.get(k).getAsString()), k);
        }
    }
}
