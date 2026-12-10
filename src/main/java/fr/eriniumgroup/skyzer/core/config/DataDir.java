package fr.eriniumgroup.skyzer.core.config;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Pattern;

/** Dossier de données versionnées {@code config/skyzer_beyond/} et copie des fichiers d'exemple. */
public final class DataDir {

    private static final Pattern SYSTEM = Pattern.compile("[a-z0-9_]{1,32}");

    private DataDir() {}

    public static Path root() {
        return FMLPaths.CONFIGDIR.get().resolve("skyzer_beyond");
    }

    /** Sous-dossier d'un système, créé à la demande. */
    public static Path of(String system) {
        if (system == null || !SYSTEM.matcher(system).matches()) {
            throw new IllegalArgumentException("nom de système invalide : " + system);
        }
        Path dir = root().resolve(system);
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new IllegalStateException("impossible de créer " + dir, e);
        }
        return dir;
    }

    /** Copie au démarrage, sans jamais écraser, les fichiers d'exemple listés dans {@code defaults/skyzer_beyond/index.txt}. */
    public static void installDefaults() {
        String base = "/defaults/skyzer_beyond/";
        try (InputStream idx = SkyzerBeyond.class.getResourceAsStream(base + "index.txt")) {
            if (idx == null) {
                return;
            }
            List<String> entries = new ArrayList<>();
            for (String line : new String(idx.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                String t = line.strip();
                if (!t.isEmpty() && !t.startsWith("#")) {
                    entries.add(t);
                }
            }
            int n = copyMissing(root(), entries, e -> SkyzerBeyond.class.getResourceAsStream(base + e));
            if (n > 0) {
                SkyzerBeyond.LOGGER.info("[skyzer_beyond] {} fichier(s) d'exemple copié(s) dans {}", n, root());
            }
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] installation des fichiers d'exemple impossible", e);
        }
    }

    /** Copie un seul fichier d'exemple (hors index), s'il n'existe pas encore : contenu activé par un réglage. */
    public static void installDefault(String entry) {
        try {
            copyMissing(root(), List.of(entry), e -> SkyzerBeyond.class.getResourceAsStream("/defaults/skyzer_beyond/" + e));
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] installation de {} impossible", entry, e);
        }
    }

    /**
     * Copie chaque entrée absente de {@code root} ; n'écrase jamais, sauf les notices {@code LISEZMOI.*} (documentation
     * du mod, tenue à jour) ; ignore les chemins douteux. Rend le nombre de fichiers écrits.
     */
    static int copyMissing(Path root, List<String> entries, Function<String, InputStream> opener) throws IOException {
        int copied = 0;
        Path normRoot = root.toAbsolutePath().normalize();
        for (String entry : entries) {
            if (entry == null || entry.isEmpty() || entry.startsWith("/") || entry.contains("..")
                    || entry.contains("\\") || entry.contains(":")) {
                SkyzerBeyond.LOGGER.warn("[skyzer_beyond] entrée d'exemple ignorée : '{}'", entry);
                continue;
            }
            Path target = normRoot.resolve(entry).normalize();
            if (!target.startsWith(normRoot)) {
                continue;
            }
            boolean notice = target.getFileName().toString().startsWith("LISEZMOI.");
            if (!notice && Files.exists(target)) {
                continue;
            }
            try (InputStream in = opener.apply(entry)) {
                if (in == null) {
                    SkyzerBeyond.LOGGER.warn("[skyzer_beyond] fichier d'exemple absent du jar : '{}'", entry);
                    continue;
                }
                byte[] content = in.readAllBytes();
                if (Files.exists(target) && Arrays.equals(content, Files.readAllBytes(target))) {
                    continue;
                }
                Files.createDirectories(target.getParent());
                Files.write(target, content);
                copied++;
            }
        }
        return copied;
    }
}
