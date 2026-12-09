package fr.eriniumgroup.skyzer.schem;

import com.mojang.logging.LogUtils;
import fr.eriniumgroup.skyzer.core.config.DataDir;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Bibliothèque de {@code .schem} : dossier de configuration d'abord, ressource du mod ensuite, avec cache par nom. */
public final class SchemLibrary {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Pattern NAME = Pattern.compile("[a-z0-9_/]{1,64}");
    private static final Map<String, Optional<SchemFile>> CACHE = new ConcurrentHashMap<>();
    private static final List<String> BUILT_IN = List.of("spawn_seuil_des_eveilles", "test/mini_v2", "test/mini_v3");

    private SchemLibrary() {}

    public static boolean validName(String name) {
        return name != null && NAME.matcher(name).matches() && !name.contains("..") && !name.startsWith("/") && !name.endsWith("/");
    }

    public static Optional<SchemFile> get(String name) {
        if (!validName(name)) {
            return Optional.empty();
        }
        return CACHE.computeIfAbsent(name, SchemLibrary::load);
    }

    private static Optional<SchemFile> load(String name) {
        try {
            Path file = DataDir.of("schem").resolve(name + ".schem");
            if (Files.isRegularFile(file)) {
                try (InputStream in = Files.newInputStream(file)) {
                    return Optional.of(SchemReader.read(in));
                }
            }
        } catch (IOException | RuntimeException | LinkageError e) {
            LOGGER.error("[schem] lecture de {} impossible", name, e);
            return Optional.empty();
        }
        try (InputStream in = SchemLibrary.class.getResourceAsStream("/assets/skyzer_beyond/schem/" + name + ".schem")) {
            if (in != null) {
                return Optional.of(SchemReader.read(in));
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.error("[schem] lecture de la ressource {} impossible", name, e);
        }
        return Optional.empty();
    }

    /** Vide le cache (les fichiers modifiés sont relus à la prochaine demande). */
    public static void reload() {
        CACHE.clear();
    }

    /** Noms connus (ressources du mod et fichiers de configuration), pour les suggestions. */
    public static List<String> names() {
        TreeSet<String> out = new TreeSet<>(BUILT_IN);
        try {
            Path root = DataDir.of("schem");
            try (Stream<Path> s = Files.walk(root)) {
                s.filter(p -> p.toString().endsWith(".schem")).forEach(p -> {
                    String rel = root.relativize(p).toString().replace('\\', '/');
                    String n = rel.substring(0, rel.length() - ".schem".length());
                    if (validName(n)) {
                        out.add(n);
                    }
                });
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("[schem] liste des fichiers de configuration impossible : {}", e.toString());
        }
        return new ArrayList<>(out);
    }
}
