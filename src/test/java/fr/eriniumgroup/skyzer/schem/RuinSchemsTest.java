package fr.eriniumgroup.skyzer.schem;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;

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
}
