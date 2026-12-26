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

    private SkyzerData() {}

    @SuppressWarnings("unchecked")
    public static synchronized <T extends SavedData> T get(MinecraftServer server, String name,
                                                           Function<CompoundTag, T> load, Supplier<T> create) {
        if (!server.isSameThread()) {
            throw new IllegalStateException("SkyzerData.get hors du fil serveur");
        }
        if (name == null || !NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("nom de données invalide : " + name);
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
                SkyzerBeyond.LOGGER.error("[skyzer_beyond] {} repris depuis sa copie saine", name);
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

    /** Écrit chaque donnée sale ; une erreur d'écriture laisse la donnée sale (réessai à la sauvegarde suivante). */
    public static synchronized void saveAll(MinecraftServer server) {
        for (Map.Entry<String, SavedData> e : REGISTRY.entrySet()) {
            SavedData d = e.getValue();
            if (!d.isDirty()) {
                continue;
            }
            try {
                CompoundTag root = new CompoundTag();
                root.putInt("DataVersion", SharedConstants.getCurrentVersion().getDataVersion().getVersion());
                root.put("data", d.save(new CompoundTag()));
                Path file = WorldPaths.root(server).resolve(e.getKey() + ".dat");
                if (DOUBLED.contains(e.getKey()) && Files.isRegularFile(file)) {
                    AtomicFiles.writeBytes(file.resolveSibling(file.getFileName() + ".sain"), Files.readAllBytes(file));
                }
                SkyzerDataFiles.write(file, root);
                d.setDirty(false);
            } catch (IOException | RuntimeException ex) {
                SkyzerBeyond.LOGGER.error("[skyzer_beyond] écriture de {} impossible", e.getKey(), ex);
            }
        }
    }

    static synchronized void markAllDirty() {
        REGISTRY.values().forEach(SavedData::setDirty);
    }

    static synchronized void clear() {
        REGISTRY.clear();
        DOUBLED.clear();
    }
}
