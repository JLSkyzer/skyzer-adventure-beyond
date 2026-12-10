package fr.eriniumgroup.skyzer.contracts;

import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.contracts.gen.InputSpec;
import fr.eriniumgroup.skyzer.contracts.gen.RawRecipeScanner;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RawRecipeScannerTest {

    private static RawRecipeScanner.RawScan scan(String json) {
        return RawRecipeScanner.scan(JsonParser.parseString(json).getAsJsonObject(),
                Set.of("forge:ingots/iron")::contains, Set.of("forge:water")::contains);
    }

    @Test
    void mekanismInfusion() {
        var s = RawRecipeScanner.scan(
                FixtureLoader.raw("raw_recipes/mekanism/metallurgic_infusing/enriched_iron.json").getAsJsonObject(),
                Set.of("forge:ingots/iron")::contains, t -> false);
        assertEquals(Set.of("mekanism:enriched_iron"), s.outputs());
        assertTrue(s.inputs().contains(new InputSpec.ItemTag("forge:ingots/iron")));
        assertTrue(s.inputs().contains(new InputSpec.NonItem("mekanism:carbon")));
        assertFalse(s.broken());
    }

    @Test
    void tagObjetInconnuSousCleItemCasse() {
        assertTrue(scan("{\"type\":\"a:b\",\"itemInput\":{\"tag\":\"forge:plates/zinc\"},\"output\":{\"item\":\"a:c\"}}").broken());
    }

    @Test
    void tagDeFluide() {
        var s = scan("{\"type\":\"a:b\",\"fluidInput\":{\"tag\":\"forge:water\"},\"results\":[{\"item\":\"a:c\"}]}");
        assertTrue(s.inputs().contains(new InputSpec.FluidTag("forge:water")));
        assertEquals(Set.of("a:c"), s.outputs());
        assertFalse(s.broken());
    }
}
