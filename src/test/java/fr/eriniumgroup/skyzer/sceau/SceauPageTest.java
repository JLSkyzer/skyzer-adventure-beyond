package fr.eriniumgroup.skyzer.sceau;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/** La page du Sceau ne laisse aucune trace du mot de passe : pas de formulaire, pas de console, champs typés. */
class SceauPageTest {

    private static final Path HTML = Path.of("src", "main", "resources", "assets", "skyzer_beyond", "html", "sceau");

    private static String res(String f) throws IOException {
        return Files.readString(HTML.resolve(f), StandardCharsets.UTF_8);
    }

    @Test
    void pasDeFormulaireNiDeLog() throws IOException {
        String html = res("index.html"), js = res("sceau.js");
        assertFalse(html.toLowerCase(Locale.ROOT).contains("<form"));
        assertFalse(js.contains("console."));
        assertTrue(html.contains("autocomplete=\"new-password\"") && html.contains("autocomplete=\"current-password\""));
        assertTrue(html.contains("type=\"password\""));
    }

    @Test
    void lesPrefixesDeclaresCouvrentLaPage() {
        SceauSetup.declareScreens();
        assertTrue(fr.eriniumgroup.skyzer.web.WebScreens.i18nPrefixes("sceau").contains("skyzer_beyond.sceau.page."));
    }
}
