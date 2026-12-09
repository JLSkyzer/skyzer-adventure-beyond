package fr.eriniumgroup.skyzer.economy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CurrencyMathTest {
    long[] V = CurrencyMath.DEFAULT_VALUES;

    @Test void coupuresOptimales() {
        assertArrayEquals(new long[]{1, 0, 0, 1, 1, 1, 1, 0, 1}, CurrencyMath.greedy(116_510, V));
        assertArrayEquals(new long[]{0, 0, 0, 0, 0, 0, 0, 0, 3}, CurrencyMath.greedy(300_000, V));
        assertArrayEquals(new long[]{0, 1, 0, 0, 0, 0, 0, 0, 0}, CurrencyMath.greedy(50, V));
    }

    @Test void nonRepresentable() {
        assertNull(CurrencyMath.greedy(5, V));
        assertNull(CurrencyMath.greedy(1_234_567, V));
    }

    @Test void systemeParDefautCanonique() {
        assertTrue(CurrencyMath.isCanonical(V));
        assertTrue(CurrencyMath.validate(V).isEmpty());
    }

    @Test void systemeNonCanoniqueDetecte() {
        assertFalse(CurrencyMath.isCanonical(new long[]{10, 30, 40}));
        assertTrue(CurrencyMath.validate(new long[]{10, 30, 40}).isPresent());
        assertTrue(CurrencyMath.validate(new long[]{10, 10, 50}).isPresent());
        assertTrue(CurrencyMath.validate(new long[]{0, 50, 100}).isPresent());
    }
}
