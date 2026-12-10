package fr.eriniumgroup.skyzer.schem;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;

import net.minecraft.core.BlockPos;

import static org.junit.jupiter.api.Assertions.*;

/** Les douze Ruines se lisent et portent les repères attendus. */
class RuinSchemsTest {

    private static SchemFile lire(String name) throws IOException {
        try (InputStream in = RuinSchemsTest.class.getResourceAsStream("/assets/skyzer_beyond/schem/ruins/" + name + ".schem")) {
            assertNotNull(in, name);
            return SchemReader.read(in);
        }
    }

    @Test
    void ruinesSeLisent() throws IOException {
        for (String family : new String[]{"seve", "engrenage", "etoiles"}) {
            for (String variant : new String[]{"small_1", "small_2", "medium_1", "complex_1"}) {
                String name = family + "/" + variant;
                SchemFile f = lire(name);
                assertTrue(f.metadata().contains("SkyzerSolY"), name + " : SkyzerSolY");
                assertTrue(f.width() <= 96 && f.length() <= 96, name + " : emprise");
                assertTrue(f.markers().stream().anyMatch(m -> m.type().equals("loot_chest")), name + " : un coffre");
                var arenas = f.markers().stream().filter(m -> m.type().equals("arena_core")).toList();
                assertEquals(variant.equals("complex_1") ? 1 : 0, arenas.size(), name + " : arena_core");
                for (var a : arenas) {
                    assertEquals(family, a.data().getString("family"), name);
                }
                // seuls les grands complexes ont un Colosse
                assertEquals(variant.equals("complex_1"), f.markers().stream().anyMatch(
                        m -> m.type().equals("sentinel") && m.data().getString("kind").equals("colossus")), name + " : colosse");
            }
        }
    }

    @Test
    void coffresDegagesEtArenesVides() throws IOException {
        for (String family : new String[]{"seve", "engrenage", "etoiles"}) {
            for (String variant : new String[]{"small_1", "small_2", "medium_1", "complex_1"}) {
                String name = family + "/" + variant;
                SchemFile f = lire(name);
                for (SchemMarker m : f.markers()) {
                    BlockPos p = m.pos();
                    if (m.type().equals("loot_chest")) {
                        // la case reste vide (le mod y pose le coffre) et le couvercle peut s'ouvrir
                        assertEquals("minecraft:air", f.stateStringAt(p.getX(), p.getY(), p.getZ()), name + " : coffre " + p);
                        assertEquals("minecraft:air", f.stateStringAt(p.getX(), p.getY() + 1, p.getZ()), name + " : couvercle " + p);
                    }
                    if (m.type().equals("arena_core")) {
                        assertAreneDegagee(f, p, name);
                    }
                }
                // porte à Sève et socle : grands complexes et moyennes Sève et Étoiles (la moyenne Engrenage a des pièges)
                if (variant.equals("complex_1") || (variant.equals("medium_1") && !family.equals("engrenage"))) {
                    assertTrue(f.palette().stream().anyMatch(b -> b.startsWith("skyzer_beyond:sap_door")), name + " : porte");
                    assertTrue(f.palette().stream().anyMatch(b -> b.startsWith("skyzer_beyond:sap_socket")), name + " : socle");
                }
            }
        }
    }

    /** Rien de plein dans un rayon de 11 autour du cœur, sur 8 blocs de haut (les chaînes suspendues exceptées). */
    private static void assertAreneDegagee(SchemFile f, BlockPos core, String name) {
        for (int dx = -11; dx <= 11; dx++) {
            for (int dz = -11; dz <= 11; dz++) {
                if (dx * dx + dz * dz > 121) {
                    continue;
                }
                for (int y = core.getY() + 1; y <= core.getY() + 8; y++) {
                    String b = f.stateStringAt(core.getX() + dx, y, core.getZ() + dz);
                    assertTrue(b.equals("minecraft:air") || b.startsWith("minecraft:chain") || b.contains("lantern")
                            || b.contains("carpet") || b.contains("candle") || b.contains("vine"),
                            name + " : arène encombrée par " + b + " en " + dx + "," + (y - core.getY()) + "," + dz);
                }
            }
        }
    }
}
