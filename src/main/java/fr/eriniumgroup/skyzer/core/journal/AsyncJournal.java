package fr.eriniumgroup.skyzer.core.journal;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.config.CoreConfig;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Journal écrit en arrière-plan par lots, un fichier par jour ({@code <prefix>-AAAA-MM-JJ.log}). {@link #append}
 * ne bloque jamais : aucune écriture disque dans le tick (§6.3, §17).
 */
public final class AsyncJournal {

    private static final Set<AsyncJournal> OPEN = ConcurrentHashMap.newKeySet();
    private static final int BATCH_LINES = 1024;

    /** Entrée de file : une ligne datée, ou un jalon de vidage. */
    private record Entry(LocalDate day, String line, CountDownLatch marker) {}

    private final Path dir;
    private final String prefix;
    private final Clock clock;
    private final long flushMillis;
    private final LinkedBlockingQueue<Entry> queue = new LinkedBlockingQueue<>();
    private final Thread worker;
    private volatile boolean closed;
    private volatile boolean warned;

    public AsyncJournal(Path dir, String prefix) {
        this(dir, prefix, Clock.systemDefaultZone(), defaultFlush());
    }

    AsyncJournal(Path dir, String prefix, Clock clock, long flushMillis) {
        this.dir = dir;
        this.prefix = prefix;
        this.clock = clock;
        this.flushMillis = flushMillis;
        this.worker = new Thread(this::run, "skyzer-journal-" + prefix);
        this.worker.setDaemon(true);
        this.worker.start();
        OPEN.add(this);
    }

    private static long defaultFlush() {
        try {
            return CoreConfig.JOURNAL_FLUSH_MILLIS != null ? CoreConfig.JOURNAL_FLUSH_MILLIS.get() : 1000;
        } catch (IllegalStateException e) {
            return 1000; // configuration pas encore chargée
        }
    }

    /** Retire en arrière-plan les fichiers de plus de {@code days} jours ; 0 : tout est gardé. */
    public void purge(int days) {
        if (days <= 0) {
            return;
        }
        LocalDate limit = LocalDate.now(clock).minusDays(days);
        Thread t = new Thread(() -> {
            try (var files = java.nio.file.Files.newDirectoryStream(dir, prefix + "-*.log")) {
                for (Path f : files) {
                    String name = f.getFileName().toString();
                    try {
                        if (LocalDate.parse(name.substring(prefix.length() + 1, name.length() - 4)).isBefore(limit)) {
                            java.nio.file.Files.delete(f);
                        }
                    } catch (java.time.format.DateTimeParseException ignored) {
                        // pas un fichier de ce journal
                    }
                }
            } catch (java.nio.file.NoSuchFileException ignored) {
                // rien n'a encore été écrit
            } catch (java.io.IOException e) {
                SkyzerBeyond.LOGGER.warn("[skyzer_beyond] could not purge journal {}", prefix, e);
            }
        }, "skyzer-journal-purge");
        t.setDaemon(true);
        t.start();
    }

    public void append(String line) {
        if (closed) {
            if (!warned) {
                warned = true;
                SkyzerBeyond.LOGGER.warn("[skyzer_beyond] journal {} closed: lines ignored", prefix);
            }
            return;
        }
        queue.add(new Entry(LocalDate.now(clock), line.replace('\r', ' ').replace('\n', ' '), null));
    }

    /** Bloque jusqu'à ce que tout ce qui était en file à l'appel soit écrit. */
    public void flush() {
        if (!worker.isAlive()) {
            drainNow();
            return;
        }
        CountDownLatch latch = new CountDownLatch(1);
        queue.add(new Entry(null, null, latch));
        try {
            latch.await(30, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** {@link #flush} puis arrêt du fil ; idempotent. */
    public void close() {
        if (closed) {
            return;
        }
        flush();
        closed = true;
        OPEN.remove(this);
        worker.interrupt();
        try {
            worker.join(5000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        drainNow();
    }

    public static void flushAll() {
        for (AsyncJournal j : List.copyOf(OPEN)) {
            j.flush();
        }
    }

    public static void closeAll() {
        for (AsyncJournal j : List.copyOf(OPEN)) {
            j.close();
        }
    }

    private void run() {
        List<Entry> batch = new ArrayList<>();
        while (!closed) {
            try {
                Entry first = queue.poll(flushMillis, TimeUnit.MILLISECONDS);
                if (first != null) {
                    batch.add(first);
                    queue.drainTo(batch, BATCH_LINES);
                }
            } catch (InterruptedException e) {
                // fermeture : on vide ce qui reste
            }
            queue.drainTo(batch);
            writeBatch(batch);
            batch.clear();
        }
        queue.drainTo(batch);
        writeBatch(batch);
    }

    private void drainNow() {
        List<Entry> rest = new ArrayList<>();
        queue.drainTo(rest);
        writeBatch(rest);
    }

    private void writeBatch(List<Entry> batch) {
        if (batch.isEmpty()) {
            return;
        }
        LocalDate day = null;
        StringBuilder sb = new StringBuilder();
        List<CountDownLatch> markers = new ArrayList<>();
        try {
            for (Entry e : batch) {
                if (e.marker() != null) {
                    markers.add(e.marker());
                    continue;
                }
                if (day != null && !day.equals(e.day())) {
                    write(day, sb);
                    sb.setLength(0);
                }
                day = e.day();
                sb.append(e.line()).append('\n');
            }
            if (day != null && sb.length() > 0) {
                write(day, sb);
            }
        } finally {
            markers.forEach(CountDownLatch::countDown);
        }
    }

    private void write(LocalDate day, StringBuilder text) {
        try {
            Files.createDirectories(dir);
            Files.writeString(dir.resolve(prefix + "-" + day + ".log"), text, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] could not write journal {}", prefix, e);
        }
    }
}
