package fr.eriniumgroup.skyzer.earlywindow;

import fr.eriniumgroup.skyzer.earlywindow.scene.EarlyTexts;
import fr.eriniumgroup.skyzer.earlywindow.scene.LayerSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** Contenu du jar de service tel que Gradle le prépare, et remplacement des calques. */
class BuildResourcesTest {

    private static final ClassLoader JAR = BuildResourcesTest.class.getClassLoader();

    @Test
    void serviceDeclare() throws IOException {
        try (InputStream in = JAR.getResourceAsStream(
                "META-INF/services/net.minecraftforge.fml.loading.ImmediateWindowProvider")) {
            assertNotNull(in);
            assertTrue(new String(in.readAllBytes(), StandardCharsets.UTF_8)
                    .contains("fr.eriniumgroup.skyzer.earlywindow.SkyzerWindow"));
        }
    }

    @Test
    void calquesDuManifestePresents(@TempDir Path gameDir) throws IOException {
        LayerSource source = LayerSource.open(gameDir, JAR);
        for (var layer : source.manifest().layers()) {
            try (InputStream in = source.open(layer.file())) {
                assertTrue(in.read() >= 0, layer.file());
            }
        }
        assertTrue(source.warnings().isEmpty());
        for (String shader : new String[] {"layer.vert", "layer.frag", "bar.frag"}) {
            assertNotNull(JAR.getResource("skyzer_loading/shaders/" + shader), shader);
        }
        assertNotNull(JAR.getResource("skyzer_loading/font/cinzel-wght.ttf"));
        assertNotNull(JAR.getResource("skyzer_loading/font/ofl.txt"));
    }

    @Test
    void langueGeneree() {
        for (String lang : new String[] {"en_us", "fr_fr"}) {
            EarlyTexts texts = EarlyTexts.load(JAR, lang);
            assertTrue(texts.keys().stream().allMatch(k -> k.startsWith("skyzer_beyond.loading.")), lang);
            assertEquals(8, texts.quotes().size(), lang);
            assertFalse(texts.get("skyzer_beyond.loading.phase.done").isEmpty(), lang);
        }
    }

    @Test
    void langueLueDansOptions(@TempDir Path gameDir) throws IOException {
        assertEquals("en_us", EarlyTexts.language(gameDir));
        Files.writeString(gameDir.resolve("options.txt"), "version:3465\nlang:fr_fr\n");
        assertEquals("fr_fr", EarlyTexts.language(gameDir));
        Files.writeString(gameDir.resolve("options.txt"), "lang:../../x\n");
        assertEquals("en_us", EarlyTexts.language(gameDir));
    }

    @Test
    void remplacementsRefusesGardentLeCalqueDuJar(@TempDir Path gameDir) throws IOException {
        Path dir = Files.createDirectories(gameDir.resolve("config/skyzer_beyond/loading/layers"));
        Files.writeString(dir.getParent().resolve("manifest.json"), "{\"version\":1}");
        Files.writeString(dir.resolve("sky.png"), "pas un png");
        LayerSource source = LayerSource.open(gameDir, JAR);
        assertEquals("sky.png", source.manifest().layers().get(0).file());
        try (InputStream in = source.open("sky.png")) {
            assertEquals(0x89, in.read());
        }
        assertEquals(2, source.warnings().size(), source.warnings().toString());
    }
}
