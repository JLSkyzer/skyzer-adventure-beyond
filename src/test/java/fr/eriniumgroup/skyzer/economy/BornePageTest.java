package fr.eriniumgroup.skyzer.economy;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.economy.borne.BorneActions;
import fr.eriniumgroup.skyzer.web.WebScreens;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/** La page de la Borne : pas d'innerHTML, pas de ressource distante, toutes ses clés traduites. */
class BornePageTest {

    private static final Path HTML = Path.of("src", "main", "resources", "assets", "skyzer_beyond", "html");
    private static final Path LANG = Path.of("src", "main", "resources", "assets", "skyzer_beyond", "lang");

    /** Vecteurs de Money.format, à retrouver dans la page (Tâche 13) : { cents, langue, attendu }. */
    static final Object[][] KIT_MONEY_VECTORS = {
            {123_450L, "fr", "1\u00a0234,50\u00a0⟡"}, {5L, "fr", "0,05\u00a0⟡"}, {0L, "fr", "0,00\u00a0⟡"},
            {-1_050L, "fr", "-10,50\u00a0⟡"}, {123_450L, "en", "1,234.50\u00a0⟡"}, {100_000_000L, "de", "1,000,000.00\u00a0⟡"}};

    private static String res(String f) throws IOException {
        return Files.readString(HTML.resolve(f), StandardCharsets.UTF_8);
    }

    private static JsonObject lang(String n) throws IOException {
        return JsonParser.parseString(Files.readString(LANG.resolve(n + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void kitMoneyPresent() throws IOException {
        String js = res("kit/kit.js");
        assertTrue(js.contains("Kit.money") && js.contains("\\u00a0"));
        for (Object[] v : KIT_MONEY_VECTORS) {
            assertEquals(v[2], Money.format((Long) v[0], new Locale((String) v[1])));
        }
    }

    @Test
    void pasDInnerHtmlNiDeRessourceDistante() throws IOException {
        String js = res("borne/borne.js"), html = res("borne/index.html"), css = res("borne/borne.css");
        assertFalse(js.contains("innerHTML") || js.contains("outerHTML") || js.contains("insertAdjacentHTML"));
        assertFalse(html.contains("http:") || html.contains("https:") || css.contains("http:") || css.contains("https:"));
        assertFalse(js.contains("console.") || js.contains("eval("));
    }

    @Test
    void clesTraduitesDansLesDeuxLangues() throws IOException {
        JsonObject fr = lang("fr_fr"), en = lang("en_us");
        String html = res("borne/index.html"), js = res("borne/borne.js");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("data-i18n(?:-placeholder)?=\"([a-z0-9_.]+)\"").matcher(html);
        int n = 0;
        while (m.find()) {
            String key = "skyzer_beyond." + m.group(1);
            assertTrue(fr.has(key) && en.has(key), key);
            n++;
        }
        assertTrue(n >= 10);
        m = java.util.regex.Pattern.compile("Kit[.]t[(]'([a-z0-9_.]+)'").matcher(js);
        while (m.find()) {
            String key = "skyzer_beyond." + m.group(1);
            assertTrue(fr.has(key) && en.has(key), key);
        }
    }

    @Test
    void clesDynamiquesCouvertes() throws IOException {
        EconomySetup.declareScreens();
        var prefixes = WebScreens.i18nPrefixes("borne");
        JsonObject fr = lang("fr_fr"), en = lang("en_us");
        java.util.List<String> keys = new java.util.ArrayList<>();
        for (TxType t : TxType.values()) {
            keys.add("skyzer_beyond.economy.borne.tx." + t.name().toLowerCase(Locale.ROOT));
        }
        for (String c : BorneActions.MESSAGES) {
            keys.add("skyzer_beyond.economy.borne.msg." + c);
        }
        for (String k : keys) {
            assertTrue(fr.has(k) && en.has(k), k);
            assertTrue(prefixes.stream().anyMatch(k::startsWith), k);
        }
    }
}
