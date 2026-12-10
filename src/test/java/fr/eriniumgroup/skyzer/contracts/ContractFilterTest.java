package fr.eriniumgroup.skyzer.contracts;

import fr.eriniumgroup.skyzer.contracts.gen.*;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ContractFilterTest {

    private final ContractFilter filter = new ContractFilter(FixtureLoader.filters());
    private final ContentSnapshot snapshot = FixtureLoader.snapshot();

    private ExclusionReason reason(String id) {
        return filter.checkItem(id, snapshot.items().get(id)).orElseThrow(() -> new AssertionError(id)).reason();
    }

    @Test
    void motInterdit() {
        Exclusion e = filter.checkItem("minecraft:command_block", snapshot.items().get("minecraft:command_block")).orElseThrow();
        assertEquals(ExclusionReason.FORBIDDEN_WORD, e.reason());
        assertEquals("command", e.detail());
        for (String id : new String[]{"minecraft:debug_stick", "minecraft:zombie_spawn_egg", "create:creative_motor",
                "minecraft:barrier", "minecraft:structure_void"}) {
            assertEquals(ExclusionReason.FORBIDDEN_WORD, reason(id), id);
        }
    }

    @Test
    void modEtExpression() {
        assertEquals(ExclusionReason.BLACKLIST_MOD, reason("securitycraft:reinforced_stone"));
        assertEquals(ExclusionReason.BLACKLIST_REGEX, reason("skyzer_test:acid_gadget"));
    }

    @Test
    void objetOrdinairePasse() {
        assertTrue(filter.checkItem("minecraft:iron_ingot", snapshot.items().get("minecraft:iron_ingot")).isEmpty());
    }

    @Test
    void motDansLeNom() {
        assertEquals(ExclusionReason.FORBIDDEN_WORD,
                filter.checkItem("x:widget", new ItemInfo("Debug Widget", Set.of())).orElseThrow().reason());
    }
}
