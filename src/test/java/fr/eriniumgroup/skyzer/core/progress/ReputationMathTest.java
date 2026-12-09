package fr.eriniumgroup.skyzer.core.progress;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReputationMathTest {
    @Test void plancherZero() { assertEquals(0, ReputationMath.addClamped(5, -10)); }
    @Test void saturation() { assertEquals(Long.MAX_VALUE, ReputationMath.addClamped(Long.MAX_VALUE - 1, 10)); }
    @Test void somme() { assertEquals(15, ReputationMath.addClamped(10, 5)); }
}
