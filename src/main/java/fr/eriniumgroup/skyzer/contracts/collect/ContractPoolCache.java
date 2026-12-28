package fr.eriniumgroup.skyzer.contracts.collect;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.contracts.ContractsConfig;
import fr.eriniumgroup.skyzer.contracts.ContractsFiles;
import fr.eriniumgroup.skyzer.contracts.gen.ContentSnapshot;
import fr.eriniumgroup.skyzer.contracts.gen.ContractPools;
import fr.eriniumgroup.skyzer.contracts.gen.PoolBuilder;
import net.minecraft.server.MinecraftServer;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Pools en cours. La photographie est prise sur le thread serveur, le calcul sur un thread à part ; une
 * construction plus ancienne n'écrase jamais une plus récente.
 */
public final class ContractPoolCache {

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "skyzer-contracts-gen");
        t.setDaemon(true);
        return t;
    });

    private static volatile ContractPools pools = ContractPools.EMPTY;
    private static int sequence;

    private ContractPoolCache() {}

    public static ContractPools pools() {
        return pools;
    }

    /** À appeler sur le thread serveur. */
    public static CompletableFuture<ContractPools> rebuild(MinecraftServer server) {
        if (!server.isSameThread()) {
            throw new IllegalStateException("pools rebuilt off the server thread");
        }
        if (!ContractsConfig.enabled()) {
            clear();
            return CompletableFuture.completedFuture(ContractPools.EMPTY);
        }
        int mine = next();
        long start = System.nanoTime();
        ContractsFiles.Loaded files = ContractsFiles.get();
        ContentSnapshot snapshot = ContentSnapshotCollector.collect(server, files.filters().allowedDimensions());
        long collectMs = (System.nanoTime() - start) / 1_000_000;
        return CompletableFuture.supplyAsync(() -> {
            ContractPools built = PoolBuilder.build(snapshot, files.filters(), files.difficulty());
            publish(mine, built);
            SkyzerBeyond.LOGGER.info(
                    "[Contracts] pools: {} items, {} mobs, {} bosses, {} biomes, {} structures, {} dimensions - collected in {} ms, computed in {} ms",
                    built.items().size(), built.entities().size(), built.bosses().size(), built.biomes().size(),
                    built.structures().size(), built.dimensions().size(), collectMs, built.buildMillis());
            return built;
        }, EXECUTOR).whenComplete((p, error) -> {
            if (error != null) {
                SkyzerBeyond.LOGGER.error("[Contracts] could not build the pools", error);
            }
        });
    }

    private static synchronized int next() {
        return ++sequence;
    }

    private static synchronized void publish(int mine, ContractPools built) {
        if (mine == sequence) {
            pools = built;
        }
    }

    public static synchronized void clear() {
        sequence++;
        pools = ContractPools.EMPTY;
    }

    public static synchronized void setForTest(ContractPools forced) {
        sequence++;
        pools = forced;
    }
}
