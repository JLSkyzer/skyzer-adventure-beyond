package fr.eriniumgroup.skyzer.crew.crest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.config.DataDir;
import fr.eriniumgroup.skyzer.crew.Crest;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Les dessins de blason. {@link #SERVER} lit {@code config/skyzer_beyond/crests/} et décide de ce qui se choisit ;
 * {@link #CLIENT} contient ce que le serveur a envoyé. Les deux connaissent les dessins du mod.
 */
public final class CrestLibrary {

    public static final CrestLibrary SERVER = new CrestLibrary();
    public static final CrestLibrary CLIENT = new CrestLibrary();
    public static final int MAX_ADDED = 48;

    public enum Kind {
        SHAPE("shapes", List.of("hexagon", "diamond", "shield", "circle", "tower", "star", "banner", "kite", "octagon", "flame")),
        PATTERN("patterns", List.of("chevron", "band", "cross", "split", "gear", "leaf", "comet", "stripes", "quarters", "crown",
                "moon", "star", "sword"));

        final String folder;
        final List<String> builtin;

        Kind(String folder, List<String> builtin) {
            this.folder = folder;
            this.builtin = builtin;
        }
    }

    public record Added(Kind kind, String name, CrestMask mask) {}

    private static final Map<String, CrestMask> BUILTIN = new ConcurrentHashMap<>();
    private volatile Map<Kind, Map<String, CrestMask>> added = Map.of();

    /** Tous les noms, ceux du mod d'abord, dans l'ordre où la page les montre ; {@code plain} (sans motif) en tête des motifs. */
    public List<String> names(Kind kind) {
        List<String> out = new ArrayList<>();
        if (kind == Kind.PATTERN) {
            out.add(Crest.NO_PATTERN);
        }
        out.addAll(kind.builtin);
        added.getOrDefault(kind, Map.of()).keySet().stream().filter(n -> !out.contains(n)).forEach(out::add);
        return out;
    }

    @Nullable
    private CrestMask mask(Kind kind, String name) {
        CrestMask own = added.getOrDefault(kind, Map.of()).get(name);
        return own != null ? own : kind.builtin.contains(name) ? BUILTIN.computeIfAbsent(kind.folder + "/" + name, CrestLibrary::builtin) : null;
    }

    private static CrestMask builtin(String path) {
        try (InputStream in = SkyzerBeyond.class.getResourceAsStream("/assets/skyzer_beyond/crests/" + path + ".png")) {
            if (in == null) {
                throw new IOException("missing from the jar");
            }
            return CrestMask.read(in.readAllBytes());
        } catch (IOException e) {
            throw new IllegalStateException("crest drawing " + path, e);
        }
    }

    /** Un dessin inconnu donne l'hexagone, ou aucun motif. */
    public int[] paint(Crest c, int size) {
        CrestMask shape = mask(Kind.SHAPE, c.shape());
        return CrestArt.paint(shape != null ? shape : mask(Kind.SHAPE, Crest.DEFAULT_SHAPE), mask(Kind.PATTERN, c.pattern()),
                c.primary(), c.secondary(), size);
    }

    /** Un joueur ne choisit que ce qui existe. */
    public Crest checked(Crest c) {
        return new Crest(names(Kind.SHAPE).contains(c.shape()) ? c.shape() : Crest.DEFAULT_SHAPE,
                names(Kind.PATTERN).contains(c.pattern()) ? c.pattern() : Crest.NO_PATTERN, c.primary(), c.secondary());
    }

    public List<Added> added() {
        List<Added> out = new ArrayList<>();
        added.forEach((kind, m) -> m.forEach((name, mask) -> out.add(new Added(kind, name, mask))));
        return out;
    }

    public void clear() {
        added = Map.of();
    }

    public synchronized void put(Added a) {
        Map<Kind, Map<String, CrestMask>> next = new LinkedHashMap<>();
        for (Kind k : Kind.values()) {
            Map<String, CrestMask> m = new TreeMap<>(added.getOrDefault(k, Map.of()));
            if (k == a.kind() && (m.size() < MAX_ADDED || m.containsKey(a.name()))) {
                m.put(a.name(), a.mask());
            }
            next.put(k, Collections.unmodifiableMap(m));
        }
        added = Collections.unmodifiableMap(next);
    }

    // ---------------------------------------------------------------- dossier du serveur

    /** Relit le dossier ; rend une ligne par fichier refusé. */
    public List<String> reload() {
        return reload(DataDir.of("crests"));
    }

    synchronized List<String> reload(Path root) {
        List<String> refused = new ArrayList<>();
        added = Map.of();
        for (Kind kind : Kind.values()) {
            Path dir = root.resolve(kind.folder);
            List<Path> files = new ArrayList<>();
            try {
                Files.createDirectories(dir);
                try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.png")) {
                    stream.forEach(files::add);
                }
            } catch (IOException e) {
                refused.add(kind.folder + ": " + e.getMessage());
                continue;
            }
            Collections.sort(files);
            for (Path f : files) {
                String file = f.getFileName().toString(), name = file.substring(0, file.length() - 4);
                try {
                    if (!Crest.validName(name) || name.equals(Crest.NO_PATTERN)) {
                        throw new IOException("name must use a-z, 0-9 and _ (32 at most)");
                    }
                    if (added.getOrDefault(kind, Map.of()).size() >= MAX_ADDED) {
                        throw new IOException("more than " + MAX_ADDED + " files");
                    }
                    if (Files.size(f) > CrestMask.MAX_BYTES) {
                        throw new IOException("file larger than " + CrestMask.MAX_BYTES / 1024 + " KiB");
                    }
                    put(new Added(kind, name, CrestMask.read(Files.readAllBytes(f))));
                } catch (IOException e) {
                    refused.add(kind.folder + "/" + file + ": " + e.getMessage());
                }
            }
        }
        refused.forEach(r -> SkyzerBeyond.LOGGER.warn("[Crews] crest drawing refused, {}", r));
        return refused;
    }
}
