package fr.eriniumgroup.skyzer.client.web.mcef;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class CreateGuardTest {

    @Test
    void rienNEstDefaitEnCasDeSucces() {
        AtomicInteger undo = new AtomicInteger();
        CreateGuard.run(() -> {}, undo::incrementAndGet);
        assertEquals(0, undo.get());
    }

    @Test
    void defaitEtRelanceTelleQuelle() {
        AtomicInteger undo = new AtomicInteger();
        IllegalStateException boom = new IllegalStateException("création");
        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> CreateGuard.run(() -> { throw boom; }, undo::incrementAndGet));
        assertSame(boom, thrown);
        assertEquals(1, undo.get());
    }

    @Test
    void uneErreurDuRangementEstAjouteeEnSupprimee() {
        IllegalStateException boom = new IllegalStateException("création");
        IllegalArgumentException suite = new IllegalArgumentException("rangement");
        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> CreateGuard.run(() -> { throw boom; }, () -> { throw suite; }));
        assertSame(boom, thrown);
        assertEquals(1, thrown.getSuppressed().length);
        assertSame(suite, thrown.getSuppressed()[0]);
    }
}
