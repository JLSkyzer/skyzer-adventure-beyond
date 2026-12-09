package fr.eriniumgroup.skyzer.economy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PaymentMathTest {
    @Test void taxe() {
        assertEquals(50, PaymentMath.tax(1_000, 500));
        assertEquals(0, PaymentMath.tax(1_000, 0));
        assertEquals(0, PaymentMath.tax(19, 500));
        assertEquals(1, PaymentMath.tax(20, 500));
        assertEquals(Money.MAX_CENTS, PaymentMath.tax(Money.MAX_CENTS, 10_000));
        assertEquals(500, PaymentMath.basisPoints(5.0));
        assertEquals(1_250, PaymentMath.basisPoints(12.5));
        assertEquals(10_000, PaymentMath.basisPoints(250));
    }
}
