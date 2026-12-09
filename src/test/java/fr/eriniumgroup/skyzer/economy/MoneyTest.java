package fr.eriniumgroup.skyzer.economy;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class MoneyTest {
    static final String NB = "\u00a0";

    @Test void formatFrancais() {
        assertEquals("1" + NB + "234,50" + NB + "⟡", Money.format(123_450, Locale.FRENCH));
        assertEquals("0,05" + NB + "⟡", Money.format(5, Locale.FRENCH));
        assertEquals("0,00" + NB + "⟡", Money.format(0, Locale.FRENCH));
        assertEquals("-10,50" + NB + "⟡", Money.format(-1_050, Locale.FRENCH));
        assertEquals("999" + NB + "999" + NB + "999" + NB + "999,99" + NB + "⟡", Money.format(Money.MAX_CENTS, Locale.FRENCH));
    }

    @Test void formatAnglais() {
        assertEquals("1,234.50" + NB + "⟡", Money.format(123_450, Locale.ENGLISH));
        assertEquals("1,000,000.00" + NB + "⟡", Money.format(100_000_000, new Locale("de")));
    }

    @Test void lecture() {
        assertEquals(1_250, Money.parse("12,5").getAsLong());
        assertEquals(1_205, Money.parse("12.05").getAsLong());
        assertEquals(123_450, Money.parse("1 234,50").getAsLong());
        assertEquals(123_450, Money.parse("1" + NB + "234,50").getAsLong());
        assertEquals(0, Money.parse("0").getAsLong());
        assertEquals(Money.MAX_CENTS, Money.parse("999999999999,99").getAsLong());
    }

    @Test void refus() {
        for (String s : new String[]{"", " ", "-1", "+1", "12,345", "1,234.50", "1.234,50", ",5", "5,", "abc", "1e3", "9999999999999", "999999999999,999"}) {
            assertTrue(Money.parse(s).isEmpty(), s);
        }
    }
}
