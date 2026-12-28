package fr.eriniumgroup.skyzer.core.persistence;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.nio.file.Files;
import java.util.Set;
import java.util.HashSet;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Accès aux {@link SavedData} du mod, stockées sous {@code <monde>/skyzer_beyond/<nom>.dat} (écart E12) par un
 * stockage maison à écriture atomique, au même instant que la sauvegarde du jeu.
 */
public final class SkyzerData {

    private static final Pattern NAME = Pattern.compile("[a-z0-9_]{1,48}");
    private static final Map<String, SavedData> REGISTRY = new LinkedHashMap<>();
    /** Données gardées en double : la version précédente reste dans {@code <nom>.dat.sain}. */
    private static final Set<String> DOUBLED = new HashSet<>();

    /** Données dont la dernière écriture a échoué. */
    private static final Queue<String> FAILED = new ConcurrentLinkedQueue<>();
    private static ExecutorService writer;

    private SkyzerData() {}

    @SuppressWarnings("unchecked")
    public static synchronized <T extends SavedData> T get(MinecraftServer server, String name,
                                                           Function<CompoundTag, T> load, Supplier<T> create) {
        if (!server.isSameThread()) {
            throw new IllegalStateException("SkyzerData.get called off the server thread");
        }
        if (name == null || !NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("invalid data name: " + name);
        }
        SavedData existing = REGISTRY.get(name);
        if (existing != null) {
            return (T) existing;
        }
        Path file = WorldPaths.root(server).resolve(name + ".dat");
        Optional<CompoundTag> root = SkyzerDataFiles.read(file);
        T data = root.isPresent() ? load.apply(root.get().getCompound("data")) : create.get();
        REGISTRY.put(name, data);
        return data;
    }

    /**
     * Comme {@link #get}, avec une copie de la version précédente à côté. Fichier illisible ou disparu : la copie est
     * reprise ; sans copie lisible alors qu'il y avait des données, {@code lost} les remplace.
     */
    @SuppressWarnings("unchecked")
    public static synchronized <T extends SavedData> T getDoubled(MinecraftServer server, String name, Function<CompoundTag, T> load,
                                                                  Supplier<T> create, Supplier<T> lost) {
        SavedData existing = REGISTRY.get(name);
        if (existing != null && server.isSameThread()) {
            return (T) existing;
        }
        Path root = WorldPaths.root(server);
        Path file = root.resolve(name + ".dat");
        Path twin = root.resolve(name + ".dat.sain");
        boolean hadData = Files.isRegularFile(file) || Files.isRegularFile(twin);
        T loaded = get(server, name, load, () -> {
            Optional<CompoundTag> saved = SkyzerDataFiles.read(twin);
            if (saved.isPresent()) {
                SkyzerBeyond.LOGGER.error("[skyzer_beyond] {} restored from its healthy copy", name);
                T data = load.apply(saved.get().getCompound("data"));
                data.setDirty();
                return data;
            }
            T data = hadData ? lost.get() : create.get();
            data.setDirty();
            return data;
        });
        DOUBLED.add(name);
        return loaded;
    }

    /**
     * Fige chaque donnée sale en mémoire, puis la compresse et l'écrit sur un autre fil. Une écriture ratée rend la donnée
     * sale de nouveau (réessai à la sauvegarde suivante).
     */
    public static synchronized void saveAll(MinecraftServer server) {
        for (String name; (name = FAILED.poll()) != null; ) {
            SavedData d = REGISTRY.get(name);
            if (d != null) {
                d.setDirty();
            }
        }
        for (Map.Entry<String, SavedData> e : REGISTRY.entrySet()) {
            SavedData d = e.getValue();
            if (!d.isDirty()) {
                continue;
            }
            String name = e.getKey();
            try {
                CompoundTag root = new CompoundTag();
                root.putInt("DataVersion", SharedConstants.getCurrentVersion().getDataVersion().getVersion());
                root.put("data", d.save(new CompoundTag()));
                // des octets, pas l'arbre : il peut partager des morceaux avec des données encore vivantes
                byte[] frozen = SkyzerDataFiles.freeze(root);
                Path file = WorldPaths.root(server).resolve(name + ".dat");
                boolean doubled = DOUBLED.contains(name);
                d.setDirty(false);
                writer().execute(() -> write(name, file, frozen, doubled));
            } catch (IOException | RuntimeException ex) {
                d.setDirty();
                SkyzerBeyond.LOGGER.error("[skyzer_beyond] could not write {}", name, ex);
            }
        }
    }

    private static void write(String name, Path file, byte[] frozen, boolean doubled) {
        try {
            if (doubled && Files.isRegularFile(file)) {
                AtomicFiles.writeBytes(file.resolveSibling(file.getFileName() + ".sain"), Files.readAllBytes(file));
            }
            SkyzerDataFiles.write(file, frozen);
        } catch (IOException | RuntimeException ex) {
            FAILED.add(name);
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] could not write {}", name, ex);
        }
    }

    private static ExecutorService writer() {
        if (writer == null) {
            ThreadPoolExecutor one = new ThreadPoolExecutor(1, 1, 10, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> new Thread(r, "skyzer-data"));
            // le fil s'éteint au repos : il ne retient jamais un jeu qui se ferme
            one.allowCoreThreadTimeOut(true);
            writer = one;
        }
        return writer;
    }

    /** Attend la fin des écritures. À l'arrêt : le fil n'est pas un démon, le jeu ne finit pas sans lui. */
    static synchronized void flush() {
        if (writer == null) {
            return;
        }
        writer.shutdown();
        try {
            while (!writer.awaitTermination(30, TimeUnit.SECONDS)) {
                SkyzerBeyond.LOGGER.warn("[skyzer_beyond] still writing data...");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        writer = null;
    }

    static synchronized void markAllDirty() {
        REGISTRY.values().forEach(SavedData::setDirty);
    }

    static synchronized void clear() {
        REGISTRY.clear();
        DOUBLED.clear();
        FAILED.clear();
    }
}
