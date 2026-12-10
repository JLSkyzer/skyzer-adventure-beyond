package fr.eriniumgroup.skyzer.chronicles;

import fr.eriniumgroup.skyzer.chronicles.model.ChronicleIds;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChronicleIdsTest {
    @Test
    void idsValides() {
        assertTrue(ChronicleIds.valid("prologue_1"));
        assertFalse(ChronicleIds.valid("Prologue"));
        assertFalse(ChronicleIds.valid("a/b"));
        assertFalse(ChronicleIds.valid("x".repeat(49)));
    }
}
