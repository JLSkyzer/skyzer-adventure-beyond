package fr.eriniumgroup.skyzer.chronicles;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.chronicles.objective.CraftObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.ItemObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.Objective;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveCodecs;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveType;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ObjectiveCodecTest {

    private static final List<String> EXAMPLES = List.of(
            "{\"type\":\"item\",\"tag\":\"minecraft:logs\",\"count\":16,\"consume\":true,\"nbt\":\"{a:1b}\",\"strict_nbt\":true}",
            "{\"type\":\"craft\",\"item\":\"minecraft:stick\",\"count\":4,\"include_smelting\":false}",
            "{\"type\":\"kill\",\"entity_tag\":\"minecraft:skeletons\",\"count\":5,\"id\":\"os\"}",
            "{\"type\":\"visit_biome\",\"biome\":\"minecraft:plains\"}",
            "{\"type\":\"visit_dimension\",\"dimension\":\"minecraft:the_nether\"}",
            "{\"type\":\"visit_structure\",\"structure_tag\":\"minecraft:village\"}",
            "{\"type\":\"place\",\"block\":\"minecraft:stone\",\"count\":2}",
            "{\"type\":\"break\",\"block_tag\":\"minecraft:logs\",\"count\":2}",
            "{\"type\":\"advancement\",\"advancement\":\"minecraft:story/mine_stone\"}",
            "{\"type\":\"xp_level\",\"level\":5}",
            "{\"type\":\"checkbox\",\"label\":{\"fr_fr\":\"Lu\",\"en_us\":\"Read\"}}",
            "{\"type\":\"event\",\"event\":\"shop_sold\",\"count\":3}",
            "{\"type\":\"fluid\",\"fluid\":\"minecraft:lava\",\"amount\":4000}",
            "{\"type\":\"energy\",\"amount\":100000}",
            "{\"type\":\"zone\",\"dimension\":\"minecraft:overworld\",\"x\":-5,\"y\":64,\"z\":9,\"radius\":16}",
            "{\"type\":\"stat\",\"stat\":\"minecraft:jump\",\"value\":500}",
            "{\"type\":\"command\"}");

    private static Objective decode(String json) {
        return ObjectiveCodecs.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).result().orElseThrow();
    }

    private static JsonElement encode(Objective o) {
        return ObjectiveCodecs.CODEC.encodeStart(JsonOps.INSTANCE, o).result().orElseThrow();
    }

    private static boolean decodeError(String json) {
        return ObjectiveCodecs.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).error().isPresent();
    }

    @Test
    void allerRetourDeChaqueType() {
        Set<ObjectiveType> seen = new HashSet<>();
        for (String json : EXAMPLES) {
            Objective o = decode(json);
            seen.add(o.type());
            assertEquals(o, decode(encode(o).toString()), json);
        }
        assertEquals(ObjectiveType.values().length, seen.size());
    }

    @Test
    void itemPossederParDefaut() {
        Objective o = decode("{\"type\":\"item\",\"item\":\"minecraft:oak_log\",\"count\":16}");
        assertEquals(16, o.required());
        assertFalse(((ItemObjective) o).consume());
    }

    @Test
    void itemEtTagEnsembleRefuse() {
        assertTrue(decodeError("{\"type\":\"item\",\"item\":\"minecraft:oak_log\",\"tag\":\"minecraft:logs\",\"count\":1}"));
    }

    @Test
    void craftCompteLaCuissonParDefaut() {
        assertTrue(((CraftObjective) decode("{\"type\":\"craft\",\"item\":\"minecraft:iron_ingot\",\"count\":1}")).includeSmelting());
    }

    @Test
    void niveauXpEstLaCible() {
        assertEquals(5, decode("{\"type\":\"xp_level\",\"level\":5}").required());
    }

    @Test
    void typeInconnuRefuse() {
        assertTrue(decodeError("{\"type\":\"walking\"}"));
    }

    @Test
    void compteHorsBornesRefuse() {
        assertTrue(decodeError("{\"type\":\"kill\",\"entity\":\"minecraft:zombie\",\"count\":0}"));
    }
}
