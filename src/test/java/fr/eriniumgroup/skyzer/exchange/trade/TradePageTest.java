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

    @Test
    void avatarParLeKit() throws IOException {
        String js = res("trade.js"), html = res("index.html"), css = res("trade.css");
        assertTrue(js.contains("Kit.renderAvatar("));
        assertFalse(js.contains("avatar/") || js.contains("'frame-") || js.contains(".src"));
        assertTrue(html.contains("kit/avatar.js") && html.contains("kit/frames.css"));
        assertFalse(html.contains("http:") || html.contains("https:") || css.contains("http:") || js.contains("http:"));
    }
}
