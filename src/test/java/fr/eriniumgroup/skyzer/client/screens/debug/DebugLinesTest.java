package fr.eriniumgroup.skyzer.client.screens.debug;

import fr.eriniumgroup.skyzer.client.screens.debug.DebugLines.Card;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DebugLinesTest {

    @Test
    void classementDesLignesVanilla() {
        var c = DebugLines.classify(List.of("Minecraft 1.20.1 (1.20.1/forge)",
                        "60 fps T: 120 vsync fancy fancy-clouds B: 2", "XYZ: 10.500 / 64.00000 / -3.500",
                        "Block: 10 64 -4 [10 0 12]", "Biome: minecraft:plains", "Mod X: ligne"),
                List.of("Java: 17.0.20 64bit", "", "§nTargeted Block: 10, 63, -4", "minecraft:grass_block"), false);
        assertEquals(List.of("XYZ: 10.500 / 64.00000 / -3.500", "Block: 10 64 -4 [10 0 12]"),
                c.cards().get(Card.POSITION));
        assertEquals(List.of("Mod X: ligne"), c.cards().get(Card.MODS));
        assertEquals(2, c.cards().get(Card.TARGET).size());
        assertEquals(List.of("Biome: minecraft:plains"), c.cards().get(Card.WORLD));
    }

    @Test
    void reducedCacheLesCoordonnees() {
        var c = DebugLines.classify(List.of("XYZ: 1 / 2 / 3", "Chunk: 0 0 0", "Facing: north"),
                List.of("§nTargeted Block: 1, 2, 3", "minecraft:stone"), true);
        assertEquals(List.of("Facing: north"), c.cards().get(Card.POSITION));
        assertNull(c.cards().get(Card.TARGET));
    }

    @Test
    void materielSousDisplayReste() {
        var c = DebugLines.classify(List.of(), List.of("Display: 1920x1080 (NVIDIA)", "carte graphique", "4.6.0"),
                false);
        assertEquals(3, c.cards().get(Card.PERFORMANCE).size());
    }

    @Test
    void lignesVidesIgnorees() {
        assertTrue(DebugLines.classify(List.of("", "  "), List.of(), false).cards().isEmpty());
    }
}
