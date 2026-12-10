package fr.eriniumgroup.skyzer.space.city;

import fr.eriniumgroup.skyzer.schem.SchemBlockEntity;
import fr.eriniumgroup.skyzer.schem.SchemFile;
import fr.eriniumgroup.skyzer.schem.SchemReader;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Les huit structures de la Cité livrées dans le jar. */
class CitySchemsTest {

    private static final List<String> QUARTERS = List.of("palace", "market", "workshop", "observatory", "gardens");
    private static final List<String> RUINS = List.of("ruin_small_a", "ruin_small_b", "frozen_house");

    private static SchemFile read(String name) throws IOException {
        Path file = Path.of(System.getProperty("skyzer.mainResources", "src/main/resources"))
                .resolve("assets/skyzer_beyond/schem/city/" + name + ".schem");
        try (InputStream in = Files.newInputStream(file)) {
            return SchemReader.read(in);
        }
    }

    private static long count(SchemFile f, String prefix) {
        long n = 0;
        for (int y = 0; y < f.height(); y++) {
            for (int z = 0; z < f.length(); z++) {
                for (int x = 0; x < f.width(); x++) {
                    n += f.stateStringAt(x, y, z).startsWith(prefix) ? 1 : 0;
                }
            }
        }
        return n;
    }

    @Test
    void schemCiteSansCoffrePreRempli() throws IOException {
        for (String name : java.util.stream.Stream.concat(QUARTERS.stream(), RUINS.stream()).toList()) {
            for (SchemBlockEntity be : read(name).blockEntities()) {
                assertTrue(!be.data().contains("Items") && !be.data().contains("LootTable"), name + " : " + be.pos());
            }
        }
    }

    @Test
    void lesQuartiersOntLeurPharesEtTiennentDansLeurIle() throws IOException {
        for (String name : QUARTERS) {
            SchemFile f = read(name);
            assertTrue(-f.offset().getX() <= 48 && -f.offset().getZ() <= 48, name + " : emprise");
            assertTrue(f.offset().getX() + f.width() <= 49 && f.offset().getZ() + f.length() <= 49, name + " : emprise");
            long lamps = count(f, "skyzer_beyond:city_lamp[lit=false]");
            assertTrue(lamps >= 8, name + " : lanternes " + lamps);
            assertEquals(name.equals("palace") ? 0 : 1, count(f, "skyzer_beyond:quarter_beacon[quarter=" + name), name);
        }
        SchemFile palace = read("palace");
        assertEquals(1, count(palace, "skyzer_beyond:rupture_altar"));
        assertEquals(9, count(palace, "skyzer_beyond:sanctum_door"));
        assertTrue(palace.markers().stream().anyMatch(m -> m.data().getString("kind").equals("boss")));
        assertTrue(palace.markers().stream().anyMatch(m -> m.data().getString("kind").equals("sanctum")));
        assertTrue(read("workshop").markers().stream().filter(m -> m.data().getString("kind").equals("wave")).count() >= 6);
        assertTrue(read("gardens").markers().stream().anyMatch(m -> m.data().getString("kind").equals("warden")));
    }

    @Test
    void lesJardinsOntDuReliefMaisUneAreneEtDesAlleesPlates() throws IOException {
        SchemFile f = read("gardens");
        int ox = -f.offset().getX();
        int oy = -f.offset().getY();
        int oz = -f.offset().getZ();
        // arène de la Gardienne et allées d'arrivée : rien de plein à hauteur de pas, hors décor
        for (int x = -34; x <= 34; x++) {
            for (int z = -34; z <= 34; z++) {
                if (Math.hypot(x, z) <= 13 || Math.abs(x) <= 2 && Math.abs(z) <= 20) {
                    String at = f.stateStringAt(x + ox, 1 + oy, z + oz);
                    assertTrue(!at.equals("minecraft:snow_block"), "relief en " + x + " " + z);
                }
            }
        }
        long buttes = 0;
        for (int x = 0; x < f.width(); x++) {
            for (int z = 0; z < f.length(); z++) {
                buttes += f.stateStringAt(x, 2 + oy, z).equals("minecraft:snow_block") ? 1 : 0;
            }
        }
        assertTrue(buttes > 200, "buttes de deux blocs et plus : " + buttes);
        assertTrue(f.height() >= 22, "grands arbres : " + f.height());
    }

    @Test
    void lesRuinesOntUnOuDeuxCoffresAButin() throws IOException {
        for (String name : RUINS) {
            var chests = read(name).markers().stream().filter(m -> m.type().equals("loot_chest")).toList();
            assertTrue(chests.size() >= 1 && chests.size() <= 2, name);
            chests.forEach(m -> assertEquals("skyzer_beyond:chests/city_ruin", m.data().getString("table"), name));
        }
    }
}
