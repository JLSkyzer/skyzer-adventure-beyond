package fr.eriniumgroup.skyzer.codex;

import fr.eriniumgroup.skyzer.codex.loot.LootGlob;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LootGlobTest {

    private static ResourceLocation rl(String id) {
        return new ResourceLocation(id);
    }

    @Test
    void etoileUnSegment() {
        assertTrue(LootGlob.matches("minecraft:chests/*", rl("minecraft:chests/simple_dungeon")));
        assertFalse(LootGlob.matches("minecraft:chests/*", rl("minecraft:chests/village/village_armorer")));
    }

    @Test
    void doubleEtoile() {
        assertTrue(LootGlob.matches("minecraft:chests/**", rl("minecraft:chests/village/village_armorer")));
    }

    @Test
    void namespaceQuelconque() {
        assertTrue(LootGlob.matches("*:chests/**", rl("create:chests/a/b")));
        assertFalse(LootGlob.matches("minecraft:chests/**", rl("create:chests/a")));
    }
}
