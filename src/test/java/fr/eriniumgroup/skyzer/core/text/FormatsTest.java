package fr.eriniumgroup.skyzer.core.text;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FormatsTest {
    private static String key(MutableComponent c) { return ((TranslatableContents) c.getContents()).getKey(); }
    private static Object[] args(MutableComponent c) { return ((TranslatableContents) c.getContents()).getArgs(); }
    private static final String P = "skyzer_beyond.format.duration.";

    @Test void zero() {
        assertEquals(P + "seconds", key(Formats.duration(0)));
        assertEquals(P + "seconds", key(Formats.duration(-5)));
    }
    @Test void secondes() {
        MutableComponent c = Formats.duration(59_999);
        assertEquals(P + "seconds", key(c));
        assertEquals(59L, args(c)[0]);
    }
    @Test void minutesEtSecondes() {
        MutableComponent c = Formats.duration(61_000);
        assertEquals(P + "pair", key(c));
        assertEquals(P + "minutes", key((MutableComponent) args(c)[0]));
        assertEquals(P + "seconds", key((MutableComponent) args(c)[1]));
    }
    @Test void heureRonde() {
        MutableComponent c = Formats.duration(3_600_000);
        assertEquals(P + "hours", key(c));
        assertEquals(1L, args(c)[0]);
    }
    @Test void joursEtHeures() {
        MutableComponent c = Formats.duration(90_061_000);
        assertEquals(P + "pair", key(c));
        assertEquals(P + "days", key((MutableComponent) args(c)[0]));
        assertEquals(P + "hours", key((MutableComponent) args(c)[1]));
    }
    @Test void positionApprochee() {
        assertEquals(new BlockPos(1008, 64, -992), Formats.approxPos(new BlockPos(1000, 64, -1000), 16));
        assertEquals(new BlockPos(0, 0, 16), Formats.approxPos(new BlockPos(7, 0, 8), 16));
    }
    @Test void grilleInvalide() {
        assertThrows(IllegalArgumentException.class, () -> Formats.approxPos(BlockPos.ZERO, 0));
    }
}
