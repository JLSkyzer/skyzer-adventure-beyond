package fr.eriniumgroup.skyzer.actionlog;

import com.mojang.logging.LogUtils;
import fr.eriniumgroup.skyzer.actionlog.store.ActionLogStore;
import fr.eriniumgroup.skyzer.actionlog.store.StoreQuery;
import fr.eriniumgroup.skyzer.core.persistence.WorldPaths;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Journal des actions d'un serveur : écriture sur son fil, recherches et purge sur un autre, jamais dans le tick. */
public final class ActionLogService {

    private static final Logger LOGGER = LogUtils.getLogger();
    @Nullable
    private static volatile ActionLogService current;

    private final MinecraftServer server;
    private final ActionLogStore store;
    private final ActionLogWriter writer;
    private final ActionLogMetrics metrics = new ActionLogMetrics();
    private final ExecutorService lookups = Executors.newSingleThreadExecutor(task -> {
        Thread t = new Thread(task, "skyzer-actionlog-lookup");
        t.setDaemon(true);
        return t;
    });

    private ActionLogService(MinecraftServer server, Path root) {
        this.server = server;
        this.store = new ActionLogStore(root);
        this.writer = new ActionLogWriter(store, ActionLogConfig.FLUSH_INTERVAL_SECONDS.get() * 1000,
                ActionLogConfig.MAX_BATCH.get(), Clock.systemDefaultZone());
    }

    /** Vide si le journal est désactivé ou le serveur arrêté. */
    public static Optional<ActionLogService> get(MinecraftServer server) {
        ActionLogService s = current;
        return s != null && s.server == server && ActionLogConfig.ENABLED.get() ? Optional.of(s) : Optional.empty();
    }

    static void start(MinecraftServer server) {
        stop();
        if (ActionLogConfig.ENABLED.get()) {
            current = new ActionLogService(server, WorldPaths.of(server, "actionlog"));
            current.purge();
        }
    }

    /** Vide la file sans rien fermer. */
    static void flushNow() {
        ActionLogService s = current;
        if (s != null) {
            s.writer.flush();
        }
    }

    static void stop() {
        ActionLogService s = current;
        if (s == null) {
            return;
        }
        current = null;
        s.lookups.shutdown();
        try {
            if (!s.lookups.awaitTermination(10, TimeUnit.SECONDS)) {
                s.lookups.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        s.writer.close();
    }

    public void record(ResourceKey<Level> dimension, ActionRecord record) {
        writer.submit(dimension.location().toString(), record);
    }

    /** Résultats les plus récents d'abord, au plus {@code maxResults}. */
    public CompletableFuture<List<ActionRecord>> query(StoreQuery q) {
        return queryHits(q).thenApply(hits -> hits.stream().map(ActionLogStore.Hit::record).toList());
    }

    /** Comme {@link #query}, avec la dimension de chaque résultat. Ce qui était en file est d'abord écrit. */
    public CompletableFuture<List<ActionLogStore.Hit>> queryHits(StoreQuery q) {
        int limit = ActionLogConfig.MAX_RESULTS.get();
        return CompletableFuture.supplyAsync(() -> {
            writer.flush();
            try {
                return store.readHits(q, limit);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }, lookups);
    }

    /** Purge hors tick ; rend le nombre de jours supprimés. */
    public CompletableFuture<Integer> purge() {
        int days = ActionLogConfig.RETENTION_DAYS.get();
        return CompletableFuture.supplyAsync(() -> {
            try {
                int removed = store.purge(LocalDate.now(), days);
                if (removed > 0) {
                    LOGGER.info("[skyzer_beyond] journal des actions : {} jour(s) purgé(s)", removed);
                }
                return removed;
            } catch (IOException e) {
                LOGGER.error("[skyzer_beyond] purge du journal des actions impossible", e);
                throw new UncheckedIOException(e);
            }
        }, lookups);
    }

    /** Taille sur disque, calculée hors tick. */
    public CompletableFuture<Long> sizeOnDisk() {
        return CompletableFuture.supplyAsync(store::sizeOnDisk, lookups);
    }

    public ActionLogMetrics metrics() {
        return metrics;
    }

    public ActionLogWriter writer() {
        return writer;
    }

    public ActionLogStore store() {
        return store;
    }
}
