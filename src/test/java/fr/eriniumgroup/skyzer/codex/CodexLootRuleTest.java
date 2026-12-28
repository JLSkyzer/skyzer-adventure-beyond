package fr.eriniumgroup.skyzer.codex;

import fr.eriniumgroup.skyzer.codex.loot.CodexLootConfig;
import fr.eriniumgroup.skyzer.codex.loot.CodexLootRule;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CodexLootRuleTest {

    private static CodexLootRule rule(String table, boolean onlyChests) {
        return new CodexLootRule(List.of(table), List.of(), onlyChests, 1.0, Map.of("a", 1));
    }

    @Test
    void blocExcluParOnlyChests() {
        assertFalse(rule("minecraft:**", true).matchesTable(new ResourceLocation("minecraft:blocks/stone")));
        assertTrue(rule("minecraft:**", false).matchesTable(new ResourceLocation("minecraft:blocks/stone")));
        assertTrue(rule("minecraft:**", true).matchesTable(new ResourceLocation("minecraft:chests/igloo_chest")));
    }

    @Test
    void reglesParDefautValides() {
        List<CodexLootRule> rules = CodexLootConfig.shipped();
        assertEquals(6, rules.size());
        // les tables précises d'abord : la première règle qui reconnaît la table décide
        assertEquals(0.5, rules.get(0).chance());
        assertEquals(0.2, rules.get(1).chance());
        assertEquals(0.35, rules.get(2).chance());
        assertEquals(0.4, rules.get(3).chance());
        assertEquals(0.08, rules.get(4).chance());
        ResourceLocation medium = new ResourceLocation("skyzer_beyond:chests/ruins/etoiles/medium");
        assertTrue(rules.get(1).matchesTable(medium));
        assertTrue(rules.get(1).collections().containsKey("resonance"));
        assertFalse(rules.get(0).matchesTable(medium));
        assertTrue(rules.get(2).matchesTable(new ResourceLocation("skyzer_beyond:chests/moon_outpost")));
        ResourceLocation small = new ResourceLocation("skyzer_beyond:chests/ruins/seve/small");
        ResourceLocation complex = new ResourceLocation("skyzer_beyond:chests/ruins/seve/complex");
        ResourceLocation city = new ResourceLocation("skyzer_beyond:chests/city_ruin");
        assertTrue(rules.get(0).matchesTable(complex));
        assertFalse(rules.get(0).matchesTable(small));
        assertTrue(rules.get(3).matchesTable(city));
        assertFalse(rules.get(3).matchesTable(small));
        assertFalse(rules.get(1).matchesTable(small));
        assertTrue(rules.get(4).matchesTable(small));
        assertTrue(rules.get(5).chance() < rules.get(4).chance());
        for (String donjon : new String[]{"dungeons_arise:chests/monastery/monastery_map", "dungeoncrawl:chests/stage_1"}) {
            assertFalse(rules.get(4).matchesTable(new ResourceLocation(donjon)));
            assertTrue(rules.get(5).matchesTable(new ResourceLocation(donjon)), donjon);
        }
    }

    @Test
    void fichierFautifRefuse() {
        assertThrows(RuntimeException.class, () -> CodexLootConfig.parse("{\"rules\":[{\"tables\":[\"a:b\"],"
                + "\"chance\":2,\"collections\":{\"a\":1}}]}"));
        assertThrows(RuntimeException.class, () -> CodexLootConfig.parse("{\"rules\":[{\"chance\":1,"
                + "\"collections\":{\"a\":1}}]}"));
    }
}
