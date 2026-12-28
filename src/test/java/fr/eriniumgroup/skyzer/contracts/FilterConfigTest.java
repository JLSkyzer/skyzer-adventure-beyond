package fr.eriniumgroup.skyzer.contracts;

import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.contracts.draw.RewardScale;
import fr.eriniumgroup.skyzer.contracts.gen.FilterConfig;
import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import fr.eriniumgroup.skyzer.contracts.model.ContractType;
import fr.eriniumgroup.skyzer.contracts.model.Difficulty;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.economy.reward.RewardTypes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class FilterConfigTest {

    @BeforeAll
    static void types() {
        RewardTypes.registerBuiltins();
    }

    private static ContractsFiles.Loaded defaults() {
        List<String> errors = new ArrayList<>();
        ContractsFiles.Loaded loaded = ContractsFiles.load(null, null, errors);
        assertTrue(errors.isEmpty(), errors.toString());
        return loaded;
    }

    @Test
    void motsInterditsParDefaut() {
        assertTrue(defaults().filters().forbiddenWords().containsAll(List.of("creative", "debug", "admin", "command",
                "barrier", "structure_void", "spawn_egg", "infinite", "test", "dummy")));
    }

    @Test
    void regexInvalideRefusee() {
        assertThrows(IllegalArgumentException.class,
                () -> FilterConfig.parse(JsonParser.parseString("{\"blacklist_regex\":[\"[\"]}")));
    }

    @Test
    void dimensionsParDefaut() {
        assertEquals(Set.of("minecraft:overworld", "minecraft:the_nether", "minecraft:the_end"),
                defaults().filters().allowedDimensions());
    }

    @Test
    void bonusDeRareteParDefaut() {
        var d = defaults().difficulty();
        assertEquals(0, d.rarityDepthBonus().get("common"));
        assertEquals(1, d.rarityDepthBonus().get("uncommon"));
        assertEquals(2, d.rarityDepthBonus().get("rare"));
        assertEquals(4, d.rarityDepthBonus().get("epic"));
        assertEquals(4, d.lootOnlyDepthBonus());
    }

    @Test
    void baremeHebdoMultiplie() {
        RewardScale.Entry e = defaults().rewards().lookup(SkyzerOrder.SEVE, ContractType.HARVEST, Difficulty.EASY,
                ContractPeriod.WEEKLY);
        assertEquals(15_000, e.eclats());
    }

    @Test
    void exemplesCompletsEtCoherents() {
        ContractsFiles.Loaded l = defaults();
        for (SkyzerOrder o : SkyzerOrder.values()) {
            assertEquals(5, l.reputation().get(o).size());
            assertFalse(l.rewardPools().roll(o, 1, new java.util.Random(1)).isEmpty());
            l.reputation().get(o).forEach(t -> {
                t.titles().forEach(id -> assertTrue(l.titles().containsKey(id), id));
                t.cosmetics().forEach(id -> assertTrue(l.cosmetics().containsKey(id), id));
            });
        }
    }

    @Test
    void prixIllisiblesRetombentSurLesDefauts() {
        assertArrayEquals(new long[]{500, 1000, 2000, 4000}, ContractsConfig.parsePrices("gratuit"));
        assertArrayEquals(new long[]{500, 1000, 2000, 4000}, ContractsConfig.parsePrices("5,-1"));
        assertArrayEquals(new long[]{500, 1000, 2000, 4000}, ContractsConfig.parsePrices(","));
        assertArrayEquals(new long[]{7, 9}, ContractsConfig.parsePrices("7, 9"));
    }
}
