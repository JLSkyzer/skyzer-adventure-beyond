package fr.eriniumgroup.skyzer.fusion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class FusionPortLootTest {

    private static void keeps(String port, String key) throws IOException {
        try (Reader r = new InputStreamReader(FusionPortLootTest.class.getResourceAsStream(
                "/data/skyzer_beyond/loot_tables/blocks/fusion_" + port + "_port.json"), StandardCharsets.UTF_8)) {
            JsonObject function = JsonParser.parseReader(r).getAsJsonObject().getAsJsonArray("pools").get(0)
                    .getAsJsonObject().getAsJsonArray("entries").get(0).getAsJsonObject()
                    .getAsJsonArray("functions").get(0).getAsJsonObject();
            assertEquals("minecraft:copy_nbt", function.get("function").getAsString());
            JsonObject op = function.getAsJsonArray("ops").get(0).getAsJsonObject();
            assertEquals(key, op.get("source").getAsString());
            assertEquals("BlockEntityTag." + key, op.get("target").getAsString());
        }
    }

    @Test
    void manaEtEnergieSuiventLePortDemonte() throws IOException {
        keeps("mana", "Mana");
        keeps("energy", "Energy");
    }
}
