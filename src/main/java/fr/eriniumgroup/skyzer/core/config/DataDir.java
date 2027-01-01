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
import java.util.stream.Stream;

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
            int gone = withdraw(root(), entries);
            if (gone > 0) {
                SkyzerBeyond.LOGGER.info("[skyzer_beyond] {} example file(s) no longer shipped removed from {}", gone, root());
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
            writeRecord(recordFile, record);
        }
        return copied;
    }

    /** Ce que le mod livrait comme démonstration et ne livre plus. */
    private static final String CHAPTERS = "chronicles/chapters/", TABLES = "chronicles/reward_tables/";

    /**
     * Retire les chapitres de démonstration que le mod ne livre plus. Un chapitre part d'un bloc, et seulement si chacun de
     * ses fichiers est exactement celui que le mod a posé : un fichier retouché ou ajouté le garde en entier. Une table part
     * si plus aucune quête ne la cite. Rend le nombre de fichiers retirés.
     */
    static int withdraw(Path root, List<String> shipped) throws IOException {
        Path recordFile = root.resolve(RECORD);
        Map<String, String> record = readRecord(recordFile);
        Map<String, List<String>> chapters = new TreeMap<>();
        List<String> tables = new ArrayList<>();
        for (String entry : record.keySet()) {
            if (shipped.contains(entry) || entry.contains("..")) {
                continue;
            }
            if (entry.startsWith(CHAPTERS) && entry.indexOf('/', CHAPTERS.length()) > 0) {
                chapters.computeIfAbsent(entry.substring(0, entry.indexOf('/', CHAPTERS.length())), k -> new ArrayList<>()).add(entry);
            } else if (entry.startsWith(TABLES)) {
                tables.add(entry);
            }
        }
        int removed = 0;
        for (Map.Entry<String, List<String>> e : chapters.entrySet()) {
            Path dir = root.resolve(e.getKey());
            boolean ours = true;
            for (Path file : files(dir)) {
                String entry = root.relativize(file).toString().replace('\\', '/');
                ours &= hash(Files.readAllBytes(file)).equals(record.get(entry));
            }
            if (ours) {
                removed += delete(root, e.getValue(), record);
                Files.deleteIfExists(dir.resolve("quests"));
                Files.deleteIfExists(dir);
            }
        }
        for (String entry : tables) {
            Path file = root.resolve(entry);
            String id = entry.substring(TABLES.length()).replace(".json", "");
            boolean used = false;
            for (Path quest : files(root.resolve(CHAPTERS))) {
                used |= Files.readString(quest, StandardCharsets.UTF_8).contains('"' + id + '"');
            }
            if (!used && (!Files.exists(file) || hash(Files.readAllBytes(file)).equals(record.get(entry)))) {
                removed += delete(root, List.of(entry), record);
            }
        }
        if (!chapters.isEmpty() || !tables.isEmpty()) {
            writeRecord(recordFile, record);
        }
        return removed;
    }

    private static List<Path> files(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> all = Files.walk(dir)) {
            return all.filter(Files::isRegularFile).toList();
        }
    }

    private static int delete(Path root, List<String> entries, Map<String, String> record) throws IOException {
        int n = 0;
        for (String entry : entries) {
            n += Files.deleteIfExists(root.resolve(entry)) ? 1 : 0;
            record.remove(entry);
        }
        return n;
    }

    private static void writeRecord(Path file, Map<String, String> record) throws IOException {
        JsonObject out = new JsonObject();
        record.forEach(out::addProperty);
        Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(out), StandardCharsets.UTF_8);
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
