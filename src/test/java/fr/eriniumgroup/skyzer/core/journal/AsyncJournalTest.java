package fr.eriniumgroup.skyzer.core.journal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class AsyncJournalTest {

    static final class MutableClock extends Clock {
        Instant now;
        MutableClock(Instant now) { this.now = now; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId z) { return this; }
        @Override public Instant instant() { return now; }
    }

    private static AsyncJournal journal(Path d, Clock c) {
        return new AsyncJournal(d, "tx", c, 50);
    }

    @Test void lesLignesSontEcritesDansLOrdre(@TempDir Path d) throws IOException {
        MutableClock c = new MutableClock(Instant.parse("2026-12-09T12:00:00Z"));
        AsyncJournal j = journal(d, c);
        j.append("a"); j.append("b"); j.append("c");
        j.flush();
        assertEquals("a\nb\nc\n", Files.readString(d.resolve("tx-2026-12-09.log")));
        j.close();
    }

    @Test void unChangementDeJourOuvreUnNouveauFichier(@TempDir Path d) throws IOException {
        MutableClock c = new MutableClock(Instant.parse("2026-12-09T23:59:00Z"));
        AsyncJournal j = journal(d, c);
        j.append("x");
        c.now = Instant.parse("2026-12-10T00:01:00Z");
        j.append("y");
        j.flush();
        assertEquals("x\n", Files.readString(d.resolve("tx-2026-12-09.log")));
        assertEquals("y\n", Files.readString(d.resolve("tx-2026-12-10.log")));
        j.close();
    }

    @Test void unSautDeLigneNeCreePasDeLigne(@TempDir Path d) throws IOException {
        AsyncJournal j = journal(d, new MutableClock(Instant.parse("2026-12-09T12:00:00Z")));
        j.append("a\nb\rc");
        j.flush();
        assertEquals("a b c\n", Files.readString(d.resolve("tx-2026-12-09.log")));
        j.close();
    }

    @Test void closeEcritToutCeQuiAttend(@TempDir Path d) throws IOException {
        AsyncJournal j = journal(d, new MutableClock(Instant.parse("2026-12-09T12:00:00Z")));
        for (int i = 0; i < 10_000; i++) {
            j.append("ligne " + i);
        }
        j.close();
        List<String> lines = Files.readAllLines(d.resolve("tx-2026-12-09.log"));
        assertEquals(10_000, lines.size());
        assertEquals("ligne 9999", lines.get(9_999));
    }

    @Test void appendApresCloseEstIgnore(@TempDir Path d) throws IOException {
        AsyncJournal j = journal(d, new MutableClock(Instant.parse("2026-12-09T12:00:00Z")));
        j.append("a");
        j.close();
        j.append("b");
        j.close();
        assertEquals("a\n", Files.readString(d.resolve("tx-2026-12-09.log")));
        try (Stream<Path> s = Files.list(d)) {
            assertEquals(1, s.count());
        }
    }

    @Test void appendNeBloquePas(@TempDir Path d) {
        AsyncJournal j = journal(d, new MutableClock(Instant.parse("2026-12-09T12:00:00Z")));
        long t0 = System.nanoTime();
        for (int i = 0; i < 100_000; i++) {
            j.append("ligne " + i);
        }
        long ms = (System.nanoTime() - t0) / 1_000_000;
        System.out.println("MESURE appendNeBloquePas : 100000 append en " + ms + " ms");
        assertTrue(ms < 2000, "100 000 append en " + ms + " ms");
        j.close();
    }
}
