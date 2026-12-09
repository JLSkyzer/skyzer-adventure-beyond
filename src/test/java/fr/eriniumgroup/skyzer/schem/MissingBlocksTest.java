package fr.eriniumgroup.skyzer.schem;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MissingBlocksTest {

    @Test
    void unSeulAvertissementParId() {
        MissingBlocks m = new MissingBlocks();
        assertTrue(m.report("waystones:waystone", "a"));
        assertFalse(m.report("waystones:waystone", "b"));
        assertTrue(m.report("create:shaft", "a"));
        assertEquals(java.util.Set.of("waystones:waystone", "create:shaft"), m.seen());
        m.clear();
        assertTrue(m.seen().isEmpty());
        assertTrue(m.report("waystones:waystone", "a"));
    }

    @Test
    void repliParDefautSansConfiguration() {
        assertEquals("minecraft:stone", SchemConfig.fallbackId());
    }
}
