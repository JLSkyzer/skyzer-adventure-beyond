package fr.eriniumgroup.skyzer.actionlog;

import com.mojang.logging.LogUtils;
import fr.eriniumgroup.skyzer.actionlog.store.ActionLogStore;
import org.slf4j.Logger;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;

/**
 * Écrit le journal sur son propre fil, par lots. {@link #submit} est le seul appel fait depuis le tick : une file
 * non bloquante, aucun verrou, aucune E/S.
 *
 * <p>Le fil n'est jamais interrompu (une interruption fermerait le canal en cours d'écriture) : on le réveille par
 * {@link LockSupport#unpark}.
 */
public final class ActionLogWriter {

    private static final Logger LOGGER = LogUtils.getLogger();
    /** Au-delà (disque plein, dossier interdit), les nouvelles actions sont perdues et le journal le dit. */
    private static final int MAX_PENDING = 1_000_000;

    /** Une entrée de file : un enregistrement, ou un jalon de vidage. */
    private record Pending(String dimId, ActionRecord record, CountDownLatch marker) {}

    private record Key(String dimId, LocalDate day, long region) {}

    private final ActionLogStore store;
    private final long intervalNanos;
    private final int maxBatch;
    private final ZoneId zone;
    private final ConcurrentLinkedQueue<Pending> queue = new ConcurrentLinkedQueue<>();
    private final AtomicInteger pending = new AtomicInteger();
    private final AtomicInteger waiting = new AtomicInteger();
    private final AtomicLong written = new AtomicLong();
    private final AtomicLong dropped = new AtomicLong();
    private final Thread worker;
    private volatile boolean closed;

    public ActionLogWriter(ActionLogStore store, int flushIntervalMillis, int maxBatch, Clock clock) {
        this.store = store;
        this.intervalNanos = TimeUnit.MILLISECONDS.toNanos(flushIntervalMillis);
        this.maxBatch = Math.max(1, maxBatch);
        this.zone = clock.getZone();
        this.worker = new Thread(this::run, "skyzer-actionlog");
        this.worker.setDaemon(true);
        this.worker.start();
    }

    public void submit(String dimId, ActionRecord record) {
        if (closed) {
            return;
        }
        if (pending.get() >= MAX_PENDING) {
            if (dropped.getAndIncrement() % 100_000 == 0) {
                LOGGER.error("[skyzer_beyond] journal des actions saturé ({} en file) : actions perdues", pending.get());
            }
            return;
        }
        queue.offer(new Pending(dimId, record, null));
        if (pending.incrementAndGet() == maxBatch) {
            LockSupport.unpark(worker);
        }
    }

    /** Bloque (30 s au plus) jusqu'à ce que tout ce qui était en file à l'appel soit écrit. Jamais dans le tick. */
    public void flush() {
        if (!worker.isAlive()) {
            return;
        }
        CountDownLatch latch = new CountDownLatch(1);
        waiting.incrementAndGet();
        queue.offer(new Pending(null, null, latch));
        LockSupport.unpark(worker);
        try {
            if (!latch.await(30, TimeUnit.SECONDS)) {
                LOGGER.warn("[skyzer_beyond] journal des actions : vidage non terminé après 30 s");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** {@link #flush} puis arrêt du fil et fermeture du stockage ; idempotent. */
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        LockSupport.unpark(worker);
        try {
            worker.join(30_000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        store.close();
    }

    public long pending() {
        return pending.get();
    }

    public long written() {
        return written.get();
    }

    public long bytesWritten() {
        return store.bytesWritten();
    }

    private void run() {
        List<Pending> batch = new ArrayList<>();
        long deadline = System.nanoTime() + intervalNanos;
        int failuresWhileClosing = 0;
        while (true) {
            boolean closing = closed;
            while (!closed && waiting.get() == 0 && pending.get() < maxBatch && System.nanoTime() < deadline) {
                LockSupport.parkNanos(Math.max(1, deadline - System.nanoTime()));
            }
            closing |= closed;
            // Un lot en échec reste en tête : il repasse avant tout le reste.
            CountDownLatch marker = null;
            while (batch.size() < maxBatch) {
                Pending next = queue.poll();
                if (next == null) {
                    break;
                }
                if (next.marker() != null) {
                    marker = next.marker();
                    break;
                }
                batch.add(next);
            }
            if (!write(batch)) {
                if (marker != null) {
                    // Le jalon attend que ce qui le précède soit écrit.
                    retryThenRelease(batch, marker);
                }
                if (closing && ++failuresWhileClosing >= 3) {
                    LOGGER.error("[skyzer_beyond] journal des actions : {} actions non écrites à l'arrêt", pending.get());
                    return;
                }
                pause();
                continue;
            }
            if (marker != null) {
                waiting.decrementAndGet();
                marker.countDown();
            }
            if (closing && queue.isEmpty()) {
                return;
            }
            if (pending.get() < maxBatch) {
                deadline = System.nanoTime() + intervalNanos;
            }
        }
    }

    private void retryThenRelease(List<Pending> batch, CountDownLatch marker) {
        for (int attempt = 0; attempt < 3; attempt++) {
            pause();
            if (write(batch)) {
                break;
            }
        }
        waiting.decrementAndGet();
        marker.countDown();
    }

    private void pause() {
        long until = System.nanoTime() + intervalNanos;
        while (!closed && System.nanoTime() < until) {
            LockSupport.parkNanos(Math.max(1, until - System.nanoTime()));
        }
    }

    /** Écrit le lot, groupé par dimension, jour et région ; n'y laisse que ce qui a échoué. */
    private boolean write(List<Pending> batch) {
        if (batch.isEmpty()) {
            return true;
        }
        Map<Key, List<Pending>> groups = new LinkedHashMap<>();
        for (Pending p : batch) {
            ActionRecord r = p.record();
            Key key = new Key(p.dimId(), LocalDate.ofInstant(Instant.ofEpochMilli(r.time()), zone), Regions.key(r.x(), r.z()));
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(p);
        }
        batch.clear();
        boolean failed = false;
        for (Map.Entry<Key, List<Pending>> group : groups.entrySet()) {
            if (!failed) {
                try {
                    Key key = group.getKey();
                    store.append(key.dimId(), key.day(), key.region(),
                            group.getValue().stream().map(Pending::record).toList());
                    written.addAndGet(group.getValue().size());
                    pending.addAndGet(-group.getValue().size());
                    continue;
                } catch (IOException | RuntimeException e) {
                    failed = true;
                    LOGGER.error("[skyzer_beyond] écriture du journal des actions impossible, nouvel essai plus tard", e);
                }
            }
            batch.addAll(group.getValue());
        }
        return !failed;
    }
}
