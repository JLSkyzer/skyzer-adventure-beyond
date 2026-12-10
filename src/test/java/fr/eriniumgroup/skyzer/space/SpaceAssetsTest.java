package fr.eriniumgroup.skyzer.space;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.schem.SchemFile;
import fr.eriniumgroup.skyzer.schem.SchemMarker;
import fr.eriniumgroup.skyzer.schem.SchemReader;
import fr.eriniumgroup.skyzer.space.equipment.EquipmentRules;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Visuels et structures lunaires : rien ne manque dans les ressources. */
class SpaceAssetsTest {

    private static final Path RESOURCES = Path.of(System.getProperty("skyzer.mainResources"));
    private static final Path ASSETS = RESOURCES.resolve("assets/skyzer_beyond");
    private static final Path DATA = RESOURCES.resolve("data/skyzer_beyond");

    private static JsonObject json(Path p) throws IOException {
        try (Reader r = Files.newBufferedReader(p)) {
            return JsonParser.parseReader(r).getAsJsonObject();
        }
    }

    private static void exists(String relative) {
        assertTrue(Files.isRegularFile(ASSETS.resolve(relative)), relative);
    }

    @Test
    void modelesTexturesEtLueurs() {
        for (String name : new String[] {"regolith_grazer", "crater_skimmer", "umbral_stalker", "fusionite_meteor",
                "space_gear"}) {
            exists("geo/entity/" + name + ".geo.json");
            exists("textures/entity/" + name + ".png");
            exists("textures/entity/" + name + "_glowmask.png");
        }
        for (String name : new String[] {"regolith_grazer", "crater_skimmer", "umbral_stalker"}) {
            exists("animations/entity/" + name + ".animation.json");
        }
        exists("geo/entity/parachute.geo.json");
        exists("textures/entity/parachute.png");
        exists("geo/entity/tier_5_rocket.geo.json");
        exists("textures/entity/rocket/tier_5_rocket.png");
        exists("textures/entity/rocket/tier_5_rocket_glowmask.png");
        for (int layer = 1; layer <= 2; layer++) {
            exists("textures/models/armor/fusion_suit_layer_" + layer + ".png");
            exists("textures/models/armor/fusion_suit_layer_" + layer + "_glowmask.png");
        }
    }

    @Test
    void variantesDeSolOntModeleEtTexture() throws IOException {
        for (String block : new String[] {"lunar_regolith", "lunar_stone", "lunar_deepstone"}) {
            for (JsonElement variant : json(ASSETS.resolve("blockstates/" + block + ".json"))
                    .getAsJsonObject("variants").getAsJsonArray("")) {
                String model = variant.getAsJsonObject().get("model").getAsString().split(":")[1];
                exists("models/" + model + ".json");
                exists("textures/" + json(ASSETS.resolve("models/" + model + ".json"))
                        .getAsJsonObject("textures").get("all").getAsString().split(":")[1] + ".png");
            }
        }
    }

    @Test
    void structuresLunaires() throws IOException {
        for (String structure : new String[] {"moon_outpost", "moon_messenger_wreck"}) {
            JsonObject s = json(DATA.resolve("worldgen/structure/" + structure + ".json"));
            assertEquals("space", s.get("gate").getAsString(), structure);
            assertTrue(s.get("max_slope").getAsInt() > 0, structure);
            for (JsonElement piece : s.getAsJsonArray("pieces")) {
                verifie(piece.getAsJsonObject().get("schem").getAsString());
            }
        }
    }

    private static void verifie(String name) throws IOException {
        SchemFile f;
        try (InputStream in = Files.newInputStream(ASSETS.resolve("schem/" + name + ".schem"))) {
            f = SchemReader.read(in);
        }
        assertTrue(f.blockEntities().isEmpty(), name + " : pas d'entité de bloc");
        // les avant-postes ont un coffre ; l'épave se fouille elle-même
        if (name.contains("wreck")) {
            assertTrue(f.palette().contains("skyzer_beyond:messenger_wreck"), name + " : bloc à fouiller");
        } else {
            assertTrue(f.markers().stream().anyMatch(m -> m.type().equals("loot_chest")), name + " : un coffre");
        }
        for (SchemMarker m : f.markers()) {
            switch (m.type()) {
                case "loot_chest" -> {
                    String[] table = m.data().getString("table").split(":");
                    assertTrue(Files.isRegularFile(RESOURCES.resolve("data/" + table[0] + "/loot_tables/" + table[1] + ".json")),
                            name + " : " + m.data().getString("table"));
                }
                case "sentinel" -> assertTrue(Stream.of("warden", "sapcaster", "drone")
                        .anyMatch(m.data().getString("kind")::equals), name + " : sentinelle");
                default -> throw new AssertionError(name + " : repère sans effet " + m.type());
            }
        }
    }

    @Test
    void equipementDessine() {
        assertEquals(0, EquipmentRules.gear(false, false, false, false, false, false));
        assertEquals(EquipmentRules.GEAR_MASK | EquipmentRules.GEAR_TANK_B,
                EquipmentRules.gear(true, false, false, true, false, false));
        assertEquals(63, EquipmentRules.gear(true, true, true, true, true, true));
    }
}
