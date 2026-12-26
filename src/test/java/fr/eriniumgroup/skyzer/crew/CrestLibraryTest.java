package fr.eriniumgroup.skyzer.crew;

import fr.eriniumgroup.skyzer.crew.crest.CrestArt;
import fr.eriniumgroup.skyzer.crew.crest.CrestLibrary;
import fr.eriniumgroup.skyzer.crew.crest.CrestMask;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** Dessins de blason : lecture d'un PNG peint à la main, couleurs posées par le jeu. */
class CrestLibraryTest {

    private static final int S = 64;

    /** Un carré vert de 40 pixels au milieu de 64, avec une bande plus sombre et une plus claire. */
    private static byte[] drawing() throws IOException {
        BufferedImage img = new BufferedImage(S, S, BufferedImage.TYPE_INT_ARGB);
        for (int y = 12; y < 52; y++) {
            for (int x = 12; x < 52; x++) {
                img.setRGB(x, y, y < 18 ? 0xFFA0FFA0 : y >= 46 ? 0xFF104010 : 0xFF20A020);
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    @Test
    void laCouleurChoisieRemplaceCelleDuDessin() throws IOException {
        int[] px = CrestArt.paint(CrestMask.read(drawing()), null, 0xC03020, 0xFFFFFF, 64);
        assertEquals(0xFFC03020, px[32 * S + 32], "couleur d'exemple -> couleur choisie");
        int light = px[17 * S + 32], dark = px[47 * S + 32];
        assertTrue((light >> 8 & 255) > 0x60, Integer.toHexString(light));
        assertTrue((dark >> 16 & 255) < 0x80, Integer.toHexString(dark));
        assertEquals(0, px[0], "transparent hors de la forme");
        assertEquals(0xFFFFFFFF, px[30 * S + 12], "bord dans la seconde couleur");
    }

    @Test
    void leClientRelitCeQueLeServeurEnvoie() throws IOException {
        CrestMask server = CrestMask.read(drawing()), client = CrestMask.readNormalized(server.png());
        assertArrayEquals(CrestArt.paint(server, null, 0x3EE6C4, 0xFF7A45, 128), CrestArt.paint(client, null, 0x3EE6C4, 0xFF7A45, 128));
    }

    @Test
    void unFichierIllisibleOuVideEstRefuse() throws IOException {
        assertThrows(IOException.class, () -> CrestMask.read(new byte[]{1, 2, 3}));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(S, S, BufferedImage.TYPE_INT_ARGB), "png", out);
        assertThrows(IOException.class, () -> CrestMask.read(out.toByteArray()));
        out.reset();
        ImageIO.write(new BufferedImage(1025, 8, BufferedImage.TYPE_INT_ARGB), "png", out);
        assertThrows(IOException.class, () -> CrestMask.read(out.toByteArray()));
    }

    /** Tous les dessins du mod existent et se peignent, seuls et combinés. */
    @Test
    void dessinsDuMod() {
        CrestLibrary lib = CrestLibrary.CLIENT;
        for (String shape : lib.names(CrestLibrary.Kind.SHAPE)) {
            for (String pattern : lib.names(CrestLibrary.Kind.PATTERN)) {
                int[] px = lib.paint(new Crest(shape, pattern, 0x3EE6C4, 0xFF7A45), 64);
                assertEquals(255, px[36 * S + 32] >>> 24, shape + " " + pattern);
            }
        }
    }

    @Test
    void unDessinRetireLaisseUnBlasonLisible() {
        Crest c = new Crest("dragon", "wolf", 1, 2);
        assertEquals(new Crest("hexagon", "plain", 1, 2), CrestLibrary.SERVER.checked(c));
        assertArrayEquals(CrestLibrary.CLIENT.paint(new Crest("hexagon", "plain", 1, 2), 64), CrestLibrary.CLIENT.paint(c, 64));
        assertEquals("dragon", Crest.load(c.save()).shape(), "le nom est gardé, le fichier peut revenir");
    }

    /** Planche à regarder : build/blasons.png. */
    @Test
    void planche() throws IOException {
        var shapes = CrestLibrary.CLIENT.names(CrestLibrary.Kind.SHAPE);
        var patterns = CrestLibrary.CLIENT.names(CrestLibrary.Kind.PATTERN);
        BufferedImage img = new BufferedImage(patterns.size() * 134, shapes.size() * 134, BufferedImage.TYPE_INT_RGB);
        for (int s = 0; s < shapes.size(); s++) {
            for (int p = 0; p < patterns.size(); p++) {
                int a = Crest.COLORS.get((s + p) % 12), b = Crest.COLORS.get((s * 5 + p * 7 + 4) % 12);
                int[] px = CrestLibrary.CLIENT.paint(new Crest(shapes.get(s), patterns.get(p), a, b), 128);
                BufferedImage one = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
                one.setRGB(0, 0, 128, 128, px, 0, 128);
                img.getGraphics().drawImage(one, p * 134 + 3, s * 134 + 3, null);
            }
        }
        Files.createDirectories(Path.of("build"));
        ImageIO.write(img, "png", Path.of("build/blasons.png").toFile());
    }
}
