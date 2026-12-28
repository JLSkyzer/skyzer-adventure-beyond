package fr.eriniumgroup.skyzer.exchange.trade;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** La page de l'échange dessine les têtes par le kit, jamais elle-même. */
class TradePageTest {

    private static final Path DIR = Path.of("src", "main", "resources", "assets", "skyzer_beyond", "html", "trade");

    private static String res(String f) throws IOException {
        return Files.readString(DIR.resolve(f), StandardCharsets.UTF_8);
    }

    /** Les têtes viennent du cadre commun, qui en contrôle l'adresse : la page n'en compose aucune. */
    @Test
    void avatarParLeCadre() throws IOException {
        String js = res("trade.js");
        assertTrue(js.contains("face("));
        assertFalse(js.contains("avatar/") || js.contains("'frame-") || js.contains(".src"));
        assertTrue(res("index.html").contains("kit/frame.js"));
    }
}
