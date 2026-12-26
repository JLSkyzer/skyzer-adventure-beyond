package fr.eriniumgroup.skyzer.client.web;

import fr.eriniumgroup.skyzer.crew.Crest;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class WebPagesTest {

    private static final String B = WebPages.BASE;

    @Test
    void pageDUnEcran() {
        assertEquals("mod://skyzer_beyond/webtest/index.html", WebPages.page("webtest"));
        assertThrows(IllegalArgumentException.class, () -> WebPages.page("../x"));
    }

    @Test
    void adressesPermises() {
        assertTrue(WebPages.isAllowed("about:blank"));
        assertTrue(WebPages.isAllowed(B + "kit/kit.css"));
        assertTrue(WebPages.isAllowed(B + "icon/minecraft/diamond_sword"));
        assertTrue(WebPages.isAllowed(B + "icon/create/cogwheel?nbt=0123456789abcdef"));
    }

    @Test
    void adressesRefusees() {
        String[] refused = {
                "https://example.com", "mod://webdisplays/main.html", B + "../x", B + "a%2e%2e/x", B + "A.html",
                B + "a b", B + "a\\b",B + "/x", B + "kit/kit.css?x=1", B + "icon/minecraft/stone?nbt=XYZ", B, null
        };
        for (String u : refused) {
            assertFalse(WebPages.isAllowed(u), String.valueOf(u));
        }
    }

    @Test
    void routes() {
        assertEquals(new WebPages.Page("/assets/skyzer_beyond/html/kit/kit.css"), WebPages.route(B + "kit/kit.css").orElseThrow());
        assertEquals(new WebPages.Icon("create", "cogwheel", "0123456789abcdef"),
                WebPages.route(B + "icon/create/cogwheel?nbt=0123456789abcdef").orElseThrow());
        assertEquals(new WebPages.Icon("minecraft", "diamond_sword", null),
                WebPages.route(B + "icon/minecraft/diamond_sword").orElseThrow());
    }

    /** Le wiki est embarqué tel quel : une image dont le nom n'est pas servi en jeu y manquerait sans bruit. */
    @Test
    void imagesDuWikiServiesEnJeu() throws IOException {
        for (String lang : new String[]{"fr", "en"}) {
            Matcher m = Pattern.compile("\"(media/[^\"]+)\"").matcher(Files.readString(Path.of("wiki/data/" + lang + ".json")));
            int n = 0;
            while (m.find()) {
                n++;
                assertTrue(WebPages.isAllowed(B + "wiki/" + m.group(1)), m.group(1));
                assertTrue(Files.isRegularFile(Path.of("wiki", m.group(1))), m.group(1));
            }
            assertTrue(n > 20, lang);
        }
    }

    @Test
    void routeBlason() {
        assertEquals(new WebPages.CrestImage(new Crest("shield", "plain", 0xFF7A45, 0x00000A), 128),
                WebPages.route(B + "crest/shield.plain.ff7a45.00000a.128.png").orElseThrow());
        for (String bad : new String[]{"shield.plain.ff7a45.00000a.4096.png", "shield.plain.ff7a4.00000a.128.png",
                "../x.plain.ff7a45.00000a.128.png", "shield.plain.ff7a45.00000a.128.png?x=1"}) {
            assertFalse(WebPages.isAllowed(B + "crest/" + bad), bad);
        }
    }

    @Test
    void routeAvatar() {
        UUID u = UUID.fromString("0f8fad5b-d9cb-469f-a165-70867728950e");
        String url = WebPages.avatarUrl(u);
        assertEquals("mod://skyzer_beyond/avatar/0f8fad5bd9cb469fa16570867728950e.png", url);
        assertTrue(WebPages.isAllowed(url));
        assertEquals(new WebPages.Avatar(u), WebPages.route(url).orElseThrow());
        String hex = "0f8fad5bd9cb469fa16570867728950e";
        String[] refused = {
                B + "avatar/" + hex.substring(1) + ".png", B + "avatar/" + hex + "0.png", B + "avatar/" + hex.toUpperCase() + ".png",
                B + "avatar/0f8fad5b-d9cb-469f-a165-70867728950e.png", B + "avatar/" + hex + ".jpg", B + "avatar/" + hex + ".png?x=1",
                B + "avatar/../kit/kit.css"
        };
        for (String r : refused) {
            assertFalse(WebPages.isAllowed(r), r);
        }
    }
}
