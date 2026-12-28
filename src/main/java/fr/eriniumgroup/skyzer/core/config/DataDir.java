package fr.eriniumgroup.skyzer.core.config;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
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
            throw new IllegalArgumentException("invalid system name: " + system);
        }
        Path dir = root().resolve(system);
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new IllegalStateException("could not create " + dir, e);
        }
        return dir;
    }

    /** Pose au démarrage les fichiers listés dans {@code defaults/skyzer_beyond/index.txt} (voir {@link #copyMissing}). */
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
                SkyzerBeyond.LOGGER.info("[skyzer_beyond] {} example file(s) copied to {}", n, root());
            }
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] could not install the example files", e);
        }
    }

    /** Copie un seul fichier d'exemple (hors index), s'il n'existe pas encore : contenu activé par un réglage. */
    public static void installDefault(String entry) {
        try {
            copyMissing(root(), List.of(entry), e -> SkyzerBeyond.class.getResourceAsStream("/defaults/skyzer_beyond/" + e));
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] could not install {}", entry, e);
        }
    }

    /** Contenu livré que le staff peut supprimer pour de bon ; ailleurs, un fichier absent est un réglage à remettre. */
    private static final List<String> DELETABLE = List.of("chronicles/chapters/", "chronicles/reward_tables/", "shop/articles/",
            "codex/", "kits/", "crests/examples/");
    /** Empreinte de chaque fichier tel que le mod l'a posé. */
    private static final String RECORD = ".installed.json";

    /**
     * Pose chaque entrée absente de {@code root} et met à jour celles que personne n'a retouchées depuis leur pose. Un
     * fichier modifié n'est jamais écrasé ; un contenu supprimé ne revient pas, sauf si tout son dossier a disparu. Les
     * notices {@code LISEZMOI.*} sont toujours tenues à jour. Rend le nombre de fichiers écrits.
     */
    static int copyMissing(Path root, List<String> entries, Function<String, InputStream> opener) throws IOException {
        int copied = 0;
        Path normRoot = root.toAbsolutePath().normalize();
        Path recordFile = normRoot.resolve(RECORD);
        Map<String, String> record = readRecord(recordFile);
        Map<String, String> before = Map.copyOf(record);
        // relevé avant la première copie, qui recrée le dossier
        Set<String> present = new HashSet<>();
        for (String entry : entries) {
            if (entry != null && entry.indexOf('/') > 0 && Files.isDirectory(normRoot.resolve(entry.substring(0, entry.indexOf('/'))))) {
                present.add(entry.substring(0, entry.indexOf('/')));
            }
        }
        for (String entry : entries) {
            if (entry == null || entry.isEmpty() || entry.startsWith("/") || entry.contains("..")
                    || entry.contains("\\") || entry.contains(":")) {
                SkyzerBeyond.LOGGER.warn("[skyzer_beyond] example entry ignored: '{}'", entry);
                continue;
            }
            Path target = normRoot.resolve(entry).normalize();
            if (!target.startsWith(normRoot)) {
                continue;
            }
            boolean exists = Files.exists(target);
            boolean notice = target.getFileName().toString().startsWith("LISEZMOI.");
            if (!exists && !notice && record.containsKey(entry) && DELETABLE.stream().anyMatch(entry::startsWith)
                    && present.contains(entry.substring(0, entry.indexOf('/')))) {
                continue;
            }
            try (InputStream in = opener.apply(entry)) {
                if (in == null) {
                    SkyzerBeyond.LOGGER.warn("[skyzer_beyond] example file missing from the jar: '{}'", entry);
                    continue;
                }
                byte[] content = in.readAllBytes();
                String hash = hash(content);
                String found = exists ? hash(Files.readAllBytes(target)) : null;
                if (hash.equals(found)) {
                    record.put(entry, hash);
                    continue;
                }
                if (exists && !notice && !found.equals(record.get(entry))) {
                    continue;
                }
                Files.createDirectories(target.getParent());
                Files.write(target, content);
                record.put(entry, hash);
                copied++;
            }
        }
        if (!record.equals(before)) {
            JsonObject out = new JsonObject();
            record.forEach(out::addProperty);
            Files.writeString(recordFile, new GsonBuilder().setPrettyPrinting().create().toJson(out), StandardCharsets.UTF_8);
        }
        return copied;
    }

    private static Map<String, String> readRecord(Path file) {
        Map<String, String> out = new TreeMap<>();
        if (Files.isRegularFile(file)) {
            try {
                JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject().entrySet()
                        .forEach(e -> out.put(e.getKey(), e.getValue().getAsString()));
            } catch (IOException | RuntimeException e) {
                // sans relevé, tout fichier présent passe pour retouché : rien n'est écrasé
                SkyzerBeyond.LOGGER.warn("[skyzer_beyond] unreadable {}, every present file is kept as is", file);
                out.clear();
            }
        }
        return out;
    }

    private static String hash(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
