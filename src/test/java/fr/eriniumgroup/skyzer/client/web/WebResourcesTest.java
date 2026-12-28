package fr.eriniumgroup.skyzer.client.web;

import fr.eriniumgroup.skyzer.contracts.ContractsFiles;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.web.WebScreens;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Gardes des ressources web (§14 bis, critères 39-40) : lues dans les sources, sans lancer le jeu. */
public class WebResourcesTest {

    private static final Path HTML = Path.of(System.getProperty("skyzer.mainResources"), "assets", "skyzer_beyond", "html");
    private static final Path JAVA = Path.of(System.getProperty("skyzer.mainJava"));
    private static final Path LANG = Path.of(System.getProperty("skyzer.mainResources"), "assets", "skyzer_beyond", "lang");

    private static final String CSP = "<meta http-equiv=\"Content-Security-Policy\" content=\"default-src mod:; "
            + "style-src mod: 'unsafe-inline'; img-src mod: data:; font-src mod: data:; connect-src 'none'; object-src 'none'; "
            + "base-uri 'none'; form-action 'none'\">";

    private static List<Path> files() throws IOException {
        try (Stream<Path> s = Files.walk(HTML)) {
            return s.filter(Files::isRegularFile).toList();
        }
    }

    private static String rel(Path p) {
        return HTML.relativize(p).toString().replace(java.io.File.separatorChar, '/');
    }

    private static String read(Path p) throws IOException {
        return Files.readString(p, StandardCharsets.UTF_8);
    }

    /** Sans commentaires (blocs et lignes entières), pour ne pas faire échouer une garde sur une phrase de commentaire. */
    private static String stripComments(String s) {
        return s.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)^\\s*//.*$", "").replaceAll("(?s)<!--.*?-->", "");
    }

    private static List<Path> ofType(String... exts) throws IOException {
        List<Path> out = new ArrayList<>();
        for (Path p : files()) {
            for (String e : exts) {
                if (p.toString().endsWith("." + e)) {
                    out.add(p);
                }
            }
        }
        return out;
    }

    @Test
    void cheminsEnMinusculesEtExtensionsPermises() throws IOException {
        Set<String> allowed = Set.of("html", "js", "css", "json", "txt", "svg", "png", "webp", "ttf", "woff2", "ogg");
        for (Path p : files()) {
            String r = rel(p);
            assertTrue(r.matches("[a-z0-9_./-]+"), "nom non permis : " + r);
            assertTrue(allowed.contains(r.substring(r.lastIndexOf('.') + 1)), "extension non permise : " + r);
        }
    }

    @Test
    void chaquePageACetteCsp() throws IOException {
        for (Path p : ofType("html")) {
            assertTrue(stripComments(read(p)).contains(CSP), "CSP manquante ou différente : " + rel(p));
        }
    }

    @Test
    void aucuneAdresseExterne() throws IOException {
        Pattern attr = Pattern.compile("(?i)(src|href)\\s*=\\s*[\"']?\\s*(https?:|//|ftp:)");
        Pattern css = Pattern.compile("(?i)(url\\(\\s*[\"']?\\s*(https?:|//)|@import)");
        for (Path p : ofType("html", "css")) {
            String s = stripComments(read(p));
            assertFalse(attr.matcher(s).find() || css.matcher(s).find(), "adresse externe : " + rel(p));
        }
        for (Path p : ofType("js")) {
            String s = stripComments(read(p));
            if (rel(p).equals("webtest/webtest.js")) {
                // L'autotest tente volontairement une requête externe pour prouver qu'elle est bloquée.
                s = s.replace("https://example.com", "");
            }
            assertFalse(s.contains("http:") || s.contains("https:"), "adresse externe : " + rel(p));
        }
    }

    @Test
    void aucunInnerHtml() throws IOException {
        List<String> banned = List.of("innerHTML", "outerHTML", "insertAdjacentHTML", "document.write", "eval(", "new Function",
                "setTimeout(\"", "setInterval(\"");
        for (Path p : ofType("js", "html")) {
            String s = stripComments(read(p));
            for (String b : banned) {
                assertFalse(s.contains(b), b + " dans " + rel(p));
            }
        }
    }

    /** Le wiki est aussi une page du jeu : son script, tenu hors des ressources, suit la même règle. */
    @Test
    void leScriptDuWikiResteSur() throws IOException {
        String s = stripComments(read(Path.of("wiki", "app.js")));
        for (String b : List.of("innerHTML", "outerHTML", "insertAdjacentHTML", "document.write", "eval(", "new Function", "http:", "https:")) {
            assertFalse(s.contains(b), b + " dans wiki/app.js");
        }
    }

    @Test
    void aucunTexteEnDur() throws IOException {
        Pattern body = Pattern.compile("(?is)<body[^>]*>(.*)</body>");
        for (Path p : ofType("html")) {
            Matcher m = body.matcher(stripComments(read(p)));
            assertTrue(m.find(), "pas de <body> : " + rel(p));
            String text = m.group(1).replaceAll("(?is)<script.*?</script>", "").replaceAll("(?is)<style.*?</style>", "")
                    .replaceAll("(?s)<[^>]*>", "");
            assertTrue(text.isBlank(), "texte en dur dans " + rel(p) + " : " + text.strip());
        }
    }

    private static final Pattern KEY_REFS = Pattern.compile(
            "data-i18n(?:-placeholder)?=\"([^\"]+)\"|\\bKit\\.t\\('([^']+)'|(?<![\\w.])t\\('([^']+)'");

    /** Raccourci d'une page : {@code const t = (k, ...a) => Kit.t('crew.ui.' + k, ...a)}. */
    private static final Pattern SHORT = Pattern.compile("(?<![\\w.$])(\\w+) = (?:\\([^)]*\\)|\\w+) => Kit\\.t\\('([^']+\\.)' \\+ \\w+");
    /** Raccourcis repris d'un script partagé : comment la page les prend, et le script qui les définit. */
    private static final Map<String, String> SHARED = Map.of("t = C.t", "contracts/cards.js", "{ t, tx } = F", "chronicles_editor/forms.js", "} = Orders", "warehouse_orders/parts.js");

    /** Clés de texte que lit une page. */
    public static Set<String> keysIn(Path p) throws IOException {
        Set<String> keys = new LinkedHashSet<>();
        String s = stripComments(read(p));
        StringBuilder known = new StringBuilder(s);
        for (Map.Entry<String, String> e : SHARED.entrySet()) {
            if (s.contains(e.getKey())) {
                known.append(stripComments(read(HTML.resolve(e.getValue()))), 0, 2000);
            }
        }
        Matcher shortcut = SHORT.matcher(known);
        boolean own = false;
        while (shortcut.find()) {
            own |= shortcut.group(1).equals("t");
            Matcher m = Pattern.compile("(?<![\\w.$])" + shortcut.group(1) + "\\('([^']+)'\\s*[,)]").matcher(s);
            while (m.find()) {
                keys.add("skyzer_beyond." + shortcut.group(2) + m.group(1));
            }
        }
        Matcher m = KEY_REFS.matcher(s);
        while (m.find()) {
            if (m.group(3) != null && own) {
                continue; // déjà lue avec son préfixe
            }
            String k = m.group(1) != null ? m.group(1) : m.group(2) != null ? m.group(2) : m.group(3);
            if (!k.endsWith(".")) {
                keys.add(k.startsWith("skyzer_beyond.") ? k : "skyzer_beyond." + k);
            }
        }
        return keys;
    }

    private static JsonObject lang(String name) throws IOException {
        return JsonParser.parseString(read(LANG.resolve(name + ".json"))).getAsJsonObject();
    }

    @Test
    void clesI18nExistantes() throws IOException {
        JsonObject en = lang("en_us");
        JsonObject fr = lang("fr_fr");
        for (Path p : ofType("html", "js")) {
            for (String k : keysIn(p)) {
                assertTrue(en.has(k), "clé absente de en_us : " + k + " (" + rel(p) + ")");
                assertTrue(fr.has(k), "clé absente de fr_fr : " + k + " (" + rel(p) + ")");
            }
        }
    }

    /** Préfixes déclarés par les sources : {@code WebScreens.declare("<id>", "<préfixe>"…)}, arguments littéraux. */
    private static Map<String, List<String>> declaredPrefixes() throws IOException {
        Pattern call = Pattern.compile("WebScreens\\.declare\\(\\s*([^)]*)\\)");
        Pattern lit = Pattern.compile("\"([^\"]*)\"");
        Map<String, List<String>> out = new TreeMap<>();
        try (Stream<Path> s = Files.walk(JAVA)) {
            for (Path p : s.filter(x -> x.toString().endsWith(".java")).toList()) {
                if (p.getFileName().toString().equals("WebScreens.java")) {
                    continue;
                }
                Matcher m = call.matcher(read(p));
                while (m.find()) {
                    String args = m.group(1);
                    String stripped = lit.matcher(args).replaceAll("").replace(",", "").strip();
                    assertTrue(stripped.isEmpty(), "WebScreens.declare à arguments non littéraux dans " + p.getFileName() + " : " + args);
                    List<String> values = new ArrayList<>();
                    Matcher l = lit.matcher(args);
                    while (l.find()) {
                        values.add(l.group(1));
                    }
                    assertFalse(values.isEmpty(), "declare vide dans " + p.getFileName());
                    out.computeIfAbsent(values.get(0), k -> new ArrayList<>()).addAll(values.subList(1, values.size()));
                }
            }
        }
        return out;
    }

    @Test
    void clesCouvertesParLesPrefixesDeLEcran() throws IOException {
        Map<String, List<String>> declared = declaredPrefixes();
        try (Stream<Path> dirs = Files.list(HTML)) {
            for (Path dir : dirs.filter(Files::isDirectory).toList()) {
                String screen = dir.getFileName().toString();
                List<String> prefixes;
                if (screen.equals("kit")) {
                    prefixes = List.of("skyzer_beyond.web.kit.");
                } else if (screen.equals("catalog")) {
                    // composant partagé par le Comptoir et les terminaux : pas un écran, ses clés sont sous le kit ou shop.ui
                    // (contrôlé par CatalogPageKeysTest, qui vérifie aussi que chaque écran qui le charge déclare ce préfixe)
                    prefixes = List.of("skyzer_beyond.web.kit.", "skyzer_beyond.shop.ui.");
                } else if (screen.equals("chronicles")) {
                    // canevas partagé du livre et de l'éditeur : pas un écran
                    prefixes = List.of("skyzer_beyond.web.kit.", "skyzer_beyond.chronicles.ui.", "skyzer_beyond.book.");
                } else if (screen.equals("warehouse_orders")) {
                    // liste des commandes partagée par quatre écrans de l'Entrepôt : pas un écran
                    prefixes = List.of("skyzer_beyond.web.kit.", "skyzer_beyond.warehouse.");
                } else {
                    assertTrue(declared.containsKey(screen), "écran sans WebScreens.declare littéral : " + screen);
                    prefixes = WebScreens.prefixesFor(screen, declared.get(screen));
                }
                try (Stream<Path> fs = Files.walk(dir)) {
                    for (Path f : fs.filter(x -> x.toString().endsWith(".html") || x.toString().endsWith(".js")).toList()) {
                        for (String k : keysIn(f)) {
                            assertTrue(prefixes.stream().anyMatch(k::startsWith), "clé hors des préfixes de " + screen + " : " + k + " (" + rel(f) + ")");
                        }
                    }
                }
            }
        }
    }

    @Test
    void lePontLitKeyCode() throws IOException {
        String kit = stripComments(read(HTML.resolve("kit/kit.js")));
        assertTrue(kit.contains("keyCode"));
        assertFalse(kit.contains(".key ===") || kit.contains(".key=="));
    }

    /** Une tête ne vient que d'une adresse contrôlée, et chaque cadre du mod a sa couleur. */
    @Test
    void avatarSansInjection() throws IOException {
        String js = stripComments(read(HTML.resolve("kit/frame.js"))), css = read(HTML.resolve("kit/frame.css"));
        assertTrue(js.contains("[0-9a-f]{32}"));
        for (String f : ContractsFiles.FRAMES) {
            assertTrue(css.contains(".f-" + f.substring("frame-".length()) + " "), f);
        }
    }

    /** Chaque sorte de trajet d'un Porteur a son mot dans le Panneau : la page le compose, aucune autre règle ne le voit. */
    @Test
    void chaqueTrajetASonMot() throws IOException {
        String js = read(HTML.resolve("warehouse_panel/panel.js"));
        String lang = read(HTML.resolve("../lang/fr_fr.json").normalize());
        for (fr.eriniumgroup.skyzer.warehouse.trip.Trip.Kind k : fr.eriniumgroup.skyzer.warehouse.trip.Trip.Kind.values()) {
            Matcher m = Pattern.compile("[{ ]" + k.name().toLowerCase(java.util.Locale.ROOT) + ": '([a-z]+)'").matcher(js);
            assertTrue(m.find(), "trajet sans mot : " + k);
            assertTrue(lang.contains("\"skyzer_beyond.warehouse.panel." + m.group(1) + "\""), "texte absent : " + m.group(1));
        }
    }

    @Test
    void licenceDeLaPolice() throws IOException {
        Path font = HTML.resolve("kit/fonts/cinzel-wght.ttf");
        if (!Files.exists(font)) {
            return; // police pas encore ajoutée (accord de Killian attendu) : titres en serif
        }
        Path licence = HTML.resolve("kit/fonts/ofl.txt");
        assertTrue(Files.exists(licence), "ofl.txt manquant à côté de la police");
        assertTrue(read(licence).toUpperCase().contains("SIL OPEN FONT LICENSE VERSION 1.1"));
    }
}
