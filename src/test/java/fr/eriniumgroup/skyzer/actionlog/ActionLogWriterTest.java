package fr.eriniumgroup.skyzer.actionlog;

import fr.eriniumgroup.skyzer.actionlog.store.ActionLogStore;
import fr.eriniumgroup.skyzer.actionlog.store.StoreQuery;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActionLogWriterTest {

    private static final String OVERWORLD = "minecraft:overworld";
    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    @TempDir Path dir;

    private static ActionRecord at(long time) {
        return new ActionRecord(time, ActionType.BLOCK_PLACE, 1, 64, 1, null, "Steve", "minecraft:stone", 1, "");
    }

    private static List<ActionRecord> readAll(ActionLogStore store) throws IOException {
        return store.read(new StoreQuery(null, 0, Long.MAX_VALUE / 2, null, r -> true), 100_000);
    }

    /** Compte les appels, note le fil, et échoue les {@code failures} premières fois. */
    private class Spy extends ActionLogStore {
        final Set<String> threads = ConcurrentHashMap.newKeySet();
        final AtomicInteger appends = new AtomicInteger();
        final AtomicInteger failures = new AtomicInteger();
        /** Région dont l'écriture échoue toujours (fichier verrouillé). */
        volatile long locked = Long.MIN_VALUE;

        Spy() {
            super(dir, PARIS);
        }

        @Override
        public synchronized void append(String dimId, LocalDate day, long region, List<ActionRecord> records)
                throws IOException {
            threads.add(Thread.currentThread().getName());
            appends.incrementAndGet();
            if (region == locked || failures.getAndDecrement() > 0) {
                throw new IOException("disque plein (essai)");
            }
            super.append(dimId, day, region, records);
        }
    }

    private ActionLogWriter writer(ActionLogStore store, int interval) {
        return new ActionLogWriter(store, interval, 2048, Clock.system(PARIS));
    }

    @Test void submitNEcritPasDansLAppelant() throws IOException {
        Spy spy = new Spy();
        ActionLogWriter w = writer(spy, 60_000);
        w.submit(OVERWORLD, at(1000));
        w.flush();
        assertEquals(Set.of("skyzer-actionlog"), spy.threads);
        assertEquals(1, w.written());
        assertEquals(0, w.pending());
        w.close();
    }

    @Test void parLots() throws IOException {
        Spy spy = new Spy();
        ActionLogWriter w = writer(spy, 60_000);
        for (int i = 0; i < 5000; i++) {
            w.submit(OVERWORLD, at(1000 + i));
        }
        w.flush();
        assertTrue(spy.appends.get() <= 3, "appends : " + spy.appends.get());
        assertEquals(5000, readAll(spy).size());
        w.close();
    }

    @Test void closeEcritToutLeReste() throws IOException {
        ActionLogWriter w = writer(new ActionLogStore(dir, PARIS), 60_000);
        for (int i = 0; i < 10; i++) {
            w.submit(OVERWORLD, at(1000 + i));
        }
        w.close();
        assertEquals(10, readAll(new ActionLogStore(dir, PARIS)).size());
    }

    @Test void lotACheval() throws IOException {
        ActionLogWriter w = writer(new ActionLogStore(dir, PARIS), 60_000);
        long midnight = ZonedDateTime.of(2026, 12, 10, 0, 0, 0, 0, PARIS).toInstant().toEpochMilli();
        w.submit(OVERWORLD, at(midnight - 1000));
        w.submit(OVERWORLD, at(midnight + 1000));
        w.close();
        assertTrue(Files.exists(dir.resolve("minecraft/overworld/2026-12-09.dat")));
        assertTrue(Files.exists(dir.resolve("minecraft/overworld/2026-12-10.dat")));
    }

    @Test void erreurDEcritureNePerdRien() throws Exception {
        Spy spy = new Spy();
        spy.failures.set(1);
        ActionLogWriter w = writer(spy, 20);
        w.submit(OVERWORLD, at(1000));
        long until = System.currentTimeMillis() + 5000;
        while (w.written() < 1 && System.currentTimeMillis() < until) {
            Thread.sleep(10);
        }
        w.close();
        assertEquals(List.of(at(1000)), readAll(spy));
        assertEquals(2, spy.appends.get());
    }

    private static ActionRecord far(long time) {
        return new ActionRecord(time, ActionType.BLOCK_PLACE, 100_000, 64, 1, null, "Alex", "minecraft:stone", 1, "");
    }

    private static void awaitWritten(ActionLogWriter w, long count) throws InterruptedException {
        long until = System.currentTimeMillis() + 5000;
        while (w.written() < count && System.currentTimeMillis() < until) {
            Thread.sleep(10);
        }
    }

    @Test void unGroupeEnEchecNeBloquePasLesAutres() throws Exception {
        Spy spy = new Spy();
        spy.locked = Regions.key(1, 1);
        // Lot de 4 : le groupe bloqué en fait à lui seul plus d'un.
        ActionLogWriter w = new ActionLogWriter(spy, 20, 4, Clock.system(PARIS));
        for (int i = 0; i < 10; i++) {
            w.submit(OVERWORLD, at(1000 + i));
        }
        for (int i = 0; i < 10; i++) {
            w.submit(OVERWORLD, far(2000 + i));
        }
        awaitWritten(w, 10);
        assertEquals(10, w.written());
        assertEquals(10, w.pending());
        spy.locked = Long.MIN_VALUE;
        awaitWritten(w, 20);
        w.close();
        assertEquals(20, readAll(spy).size());
    }

    @Test void aLaFermetureLesEssaisAttendent() throws IOException {
        Spy spy = new Spy();
        // Trois échecs de suite : sans attente entre les essais, ils s'épuiseraient en quelques millisecondes.
        spy.failures.set(3);
        ActionLogWriter w = writer(spy, 60_000);
        w.submit(OVERWORLD, at(1000));
        long start = System.nanoTime();
        w.close();
        long millis = (System.nanoTime() - start) / 1_000_000;
        assertEquals(1, readAll(spy).size());
        assertTrue(millis >= 2500 && millis < 15_000, "durée : " + millis + " ms");
    }

    @Test void aLaFermetureUnFichierVerrouilleNeRetientPasIndefiniment() throws IOException {
        Spy spy = new Spy();
        spy.locked = Regions.key(1, 1);
        ActionLogWriter w = writer(spy, 60_000);
        w.submit(OVERWORLD, at(1000));
        w.submit(OVERWORLD, far(1000));
        long start = System.nanoTime();
        w.close();
        assertTrue((System.nanoTime() - start) / 1_000_000 < 15_000);
        assertEquals(1, readAll(spy).size());
    }
}
