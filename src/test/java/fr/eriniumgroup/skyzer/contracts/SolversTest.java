package fr.eriniumgroup.skyzer.contracts;

import fr.eriniumgroup.skyzer.contracts.gen.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SolversTest {

    private final ContentSnapshot snapshot = FixtureLoader.snapshot();
    private final FilterConfig filters = FixtureLoader.filters();
    private final ObtainabilitySolver.Obtainability obtain = ObtainabilitySolver.solve(snapshot, filters);
    private final FindabilitySolver.Findability find = FindabilitySolver.solve(snapshot, filters, obtain.depth()::containsKey);

    @Test
    void profondeurs() {
        assertEquals(0, obtain.depth().get("minecraft:raw_iron"));
        assertEquals(1, obtain.depth().get("minecraft:iron_ingot"));
        assertEquals(2, obtain.depth().get("minecraft:iron_block"));
        assertEquals(2, obtain.depth().get("mekanism:enriched_iron"));
        assertTrue(obtain.depth().containsKey("skyzer_test:acid_gadget"));
    }

    @Test
    void inaccessibles() {
        assertTrue(obtain.brokenOnly().contains("skyzer_test:orphan_gear"));
        assertFalse(obtain.depth().containsKey("skyzer_test:orphan_gear"));
        assertFalse(obtain.depth().containsKey("skyzer_test:mystery_block"));
        assertFalse(obtain.depth().containsKey("minecraft:knowledge_book"));
    }

    @Test
    void seulementEnCoffre() {
        assertTrue(obtain.lootOnly().contains("minecraft:heart_of_the_sea"));
        assertFalse(obtain.lootOnly().contains("minecraft:raw_iron"));
    }

    @Test
    void mobsEtBoss() {
        assertTrue(find.entities().containsAll(java.util.List.of("minecraft:zombie", "minecraft:blaze",
                "minecraft:wither_skeleton")));
        assertTrue(find.bosses().contains("minecraft:wither"));
        assertFalse(find.bosses().contains("minecraft:ender_dragon"));
    }

    @Test
    void lieuxExclus() {
        assertEquals(ExclusionReason.NOT_FINDABLE, find.excluded().get("twilightforest:naga"));
        assertEquals(ExclusionReason.NOT_GENERATED, find.excluded().get("biomesoplenty:unused_biome"));
        assertEquals(ExclusionReason.DIMENSION_NOT_ALLOWED, find.excluded().get("minecraft:the_end"));
        assertTrue(find.structures().contains("minecraft:village_plains"));
        assertFalse(find.structures().contains("minecraft:end_city"));
    }
}
