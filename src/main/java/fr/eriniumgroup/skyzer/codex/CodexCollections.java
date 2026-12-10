package fr.eriniumgroup.skyzer.codex;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.contracts.ContractsFiles;
import fr.eriniumgroup.skyzer.core.config.DataDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Les collections chargées. Un fichier refusé est signalé et laissé intact ; ses fragments restent inertes. */
public final class CodexCollections {

    public static final int MAX_COLLECTIONS = 128;

    /** Bilan d'un chargement. */
    public record Report(int loaded, List<String> errors) {
    }

    private static volatile Map<String, CodexCollection> all = Map.of();

    private CodexCollections() {}

    public static Map<String, CodexCollection> all() {
        return all;
    }

    public static Optional<CodexCollection> get(String id) {
        return Optional.ofNullable(all.get(id));
    }

    public static synchronized Report reload() {
        List<String> errors = new ArrayList<>();
        Map<String, Path> files = new TreeMap<>();
        try (DirectoryStream<Path> dir = Files.newDirectoryStream(DataDir.of("codex"), "*.json")) {
            for (Path file : dir) {
                String name = file.getFileName().toString();
                files.put(name.substring(0, name.length() - ".json".length()), file);
            }
        } catch (IOException | IllegalStateException e) {
            errors.add("codex/ : " + e.getMessage());
            SkyzerBeyond.LOGGER.error("[Codex] dossier des collections illisible", e);
            return new Report(all.size(), errors);
        }
        Map<String, CodexCollection> loaded = new LinkedHashMap<>();
        for (Map.Entry<String, Path> e : files.entrySet()) {
            try {
                if (loaded.size() >= MAX_COLLECTIONS) {
                    throw new IllegalArgumentException("plus de " + MAX_COLLECTIONS + " collections");
                }
                CodexCollection c = read(e.getValue(), e.getKey());
                if (c.planResult().isEmpty()) {
                    throw new IllegalArgumentException("rewards.plan.item : objet inconnu " + c.plan().item());
                }
                warnUnknownRewards(c);
                loaded.put(c.id(), c);
            } catch (IOException | RuntimeException ex) {
                errors.add(e.getKey() + ".json : " + ex.getMessage());
                SkyzerBeyond.LOGGER.error("[Codex] collection refusée, fichier conservé : {} ({})", e.getValue(),
                        ex.getMessage());
            }
        }
        all = Collections.unmodifiableMap(loaded);
        return new Report(loaded.size(), errors);
    }

    private static CodexCollection read(Path file, String id) throws IOException {
        byte[] raw = Files.readAllBytes(file);
        int start = raw.length >= 3 && (raw[0] & 0xFF) == 0xEF && (raw[1] & 0xFF) == 0xBB && (raw[2] & 0xFF) == 0xBF
                ? 3 : 0;
        JsonElement json = JsonParser.parseString(new String(raw, start, raw.length - start, StandardCharsets.UTF_8));
        return CodexCollection.parse(json, id);
    }

    /**
     * Un titre ou un cosmétique pas encore défini ne refuse pas la collection : la récompense attend qu'il le soit
     * (rien n'est perdu), le staff est prévenu ici.
     */
    private static void warnUnknownRewards(CodexCollection c) {
        c.titleReward().filter(t -> !ContractsFiles.get().titles().containsKey(t)).ifPresent(t -> SkyzerBeyond.LOGGER
                .error("[Codex] {} : titre « {} » absent des fichiers de titles/ ; la récompense attendra qu'il y soit",
                        c.id(), t));
        c.cosmeticReward().filter(x -> !ContractsFiles.get().cosmetics().containsKey(x)).ifPresent(x -> SkyzerBeyond.LOGGER
                .error("[Codex] {} : cosmétique « {} » absent de cosmetics/cosmetics.json ; la récompense attendra",
                        c.id(), x));
    }

    public static synchronized void setForTest(Map<String, CodexCollection> collections) {
        all = Collections.unmodifiableMap(new LinkedHashMap<>(collections));
    }
}
