package fr.eriniumgroup.skyzer.shop.web;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.shop.OrderChannel;
import fr.eriniumgroup.skyzer.shop.OrderStatus;
import fr.eriniumgroup.skyzer.shop.Trend;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Le composant partagé {@code html/catalog/catalog.js} vit hors du dossier de l'écran : on ne compte pas sur le suivi des
 * balises script. Ses clés, et celles des pages qui le chargent, sont sous {@code skyzer_beyond.shop.ui.} (ou le kit).
 */
class CatalogPageKeysTest {

    private static final Path HTML = Path.of(System.getProperty("skyzer.mainResources"), "assets", "skyzer_beyond", "html");
    private static final Path JAVA = Path.of(System.getProperty("skyzer.mainJava"));
    private static final Path LANG = Path.of(System.getProperty("skyzer.mainResources"), "assets", "skyzer_beyond", "lang");
    private static final String SHOP_UI = "skyzer_beyond.shop.ui.";

    private static final Pattern KEY_REFS = Pattern.compile(
            "data-i18n(?:-placeholder)?=\"([^\"]+)\"|\\bKit\\.t\\('([^']+)'|(?<![\\w.])t\\('([^']+)'");

    private static String read(Path p) throws IOException {
        return Files.readString(p, StandardCharsets.UTF_8);
    }

    private static String stripComments(String s) {
        return s.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)^\\s*//.*$", "").replaceAll("(?s)<!--.*?-->", "");
    }

    private static Set<String> keysIn(Path p) throws IOException {
        Set<String> keys = new LinkedHashSet<>();
        Matcher m = KEY_REFS.matcher(stripComments(read(p)));
        while (m.find()) {
            String k = m.group(1) != null ? m.group(1) : m.group(2) != null ? m.group(2) : m.group(3);
            keys.add(k.startsWith("skyzer_beyond.") ? k : "skyzer_beyond." + k);
        }
        return keys;
    }

    private static JsonObject lang(String name) throws IOException {
        return JsonParser.parseString(read(LANG.resolve(name + ".json"))).getAsJsonObject();
    }

    private static List<Path> pageFiles(String dir) throws IOException {
        try (Stream<Path> s = Files.walk(HTML.resolve(dir))) {
            return s.filter(p -> p.toString().endsWith(".js") || p.toString().endsWith(".html")).toList();
        }
    }

    @Test
    void clesDuCatalogueSousShopUi() throws IOException {
        JsonObject en = lang("en_us"), fr = lang("fr_fr");
        List<Path> files = new ArrayList<>(pageFiles("catalog"));
        files.addAll(pageFiles("comptoir"));
        int total = 0;
        for (Path f : files) {
            for (String k : keysIn(f)) {
                total++;
                assertTrue(k.startsWith("skyzer_beyond.web.kit.") || k.startsWith(SHOP_UI), "clé hors de shop.ui / kit : " + k + " (" + f.getFileName() + ")");
                assertTrue(en.has(k) && fr.has(k), "clé absente d'une langue : " + k);
            }
        }
        assertTrue(total > 20, "le test ne lit presque aucune clé : " + total);
    }

    /** Clés que le composant compose à l'exécution (préfixe + valeur) : chaque valeur possible doit être traduite. */
    @Test
    void clesComposeesParLePreflixe() throws IOException {
        JsonObject en = lang("en_us"), fr = lang("fr_fr");
        List<String> keys = new ArrayList<>();
        for (OrderStatus s : OrderStatus.values()) {
            keys.add(SHOP_UI + "status." + s.name().toLowerCase(Locale.ROOT));
        }
        for (OrderChannel c : OrderChannel.values()) {
            keys.add(SHOP_UI + "channel." + c.name().toLowerCase(Locale.ROOT));
        }
        for (Trend t : Trend.values()) {
            keys.add(SHOP_UI + "trend." + t.name().toLowerCase(Locale.ROOT));
        }
        for (SkyzerOrder o : SkyzerOrder.values()) {
            keys.add(SHOP_UI + "order." + o.id());
        }
        for (String s : List.of("name", "price_asc", "price_desc", "trend")) {
            keys.add(SHOP_UI + "sort_" + s);
        }
        for (String k : keys) {
            assertTrue(en.has(k) && fr.has(k), "clé composée absente : " + k);
        }
    }

    @Test
    void ecransQuiChargentLeCatalogueDeclarentShopUi() throws IOException {
        // Écrans qui chargent catalog.js : le Comptoir (ce plan, tâche 6) et les terminaux (tâche 9, déclarés par MessengerSetup).
        List<String> mustDeclare = List.of("comptoir");
        List<String> declaredWhenPresent = List.of("terminal_commande", "shipping_terminal");
        Pattern call = Pattern.compile("WebScreens\\.declare\\(\\s*\"([a-z0-9_]+)\"\\s*((?:,\\s*\"[^\"]*\"\\s*)*)\\)");
        java.util.Map<String, Set<String>> prefixes = new java.util.HashMap<>();
        try (Stream<Path> s = Files.walk(JAVA)) {
            for (Path p : s.filter(x -> x.toString().endsWith(".java")).toList()) {
                Matcher m = call.matcher(read(p));
                while (m.find()) {
                    Set<String> set = prefixes.computeIfAbsent(m.group(1), k -> new LinkedHashSet<>());
                    Matcher l = Pattern.compile("\"([^\"]*)\"").matcher(m.group(2));
                    while (l.find()) {
                        set.add(l.group(1));
                    }
                }
            }
        }
        for (String screen : mustDeclare) {
            assertTrue(prefixes.containsKey(screen), "écran non déclaré : " + screen);
            assertTrue(prefixes.get(screen).contains(SHOP_UI), screen + " doit déclarer " + SHOP_UI + " : " + prefixes.get(screen));
        }
        for (String screen : declaredWhenPresent) {
            if (prefixes.containsKey(screen)) {
                assertTrue(prefixes.get(screen).contains(SHOP_UI), screen + " doit déclarer " + SHOP_UI + " : " + prefixes.get(screen));
            }
        }
        assertFalse(prefixes.isEmpty());
    }
}
