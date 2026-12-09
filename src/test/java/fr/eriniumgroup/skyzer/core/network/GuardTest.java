package fr.eriniumgroup.skyzer.core.network;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GuardTest {
    @Test void positif() {
        assertTrue(Guard.positive(1));
        assertFalse(Guard.positive(0));
        assertFalse(Guard.positive(-1));
    }
    @Test void bornesIncluses() {
        assertTrue(Guard.between(5, 5, 10));
        assertTrue(Guard.between(10, 5, 10));
        assertFalse(Guard.between(4, 5, 10));
        assertFalse(Guard.between(11, 5, 10));
        assertFalse(Guard.between(Long.MIN_VALUE, 0, 1));
    }
    @Test void texteCourt() {
        assertTrue(Guard.shortString("Steve", 16));
        assertFalse(Guard.shortString(null, 16));
        assertFalse(Guard.shortString("", 16));
        assertFalse(Guard.shortString("a".repeat(17), 16));
        assertFalse(Guard.shortString("a\nb", 16));
        assertFalse(Guard.shortString("a\u0000", 16));
        assertTrue(Guard.shortString("Éclat ⟡", 16));
    }
}
