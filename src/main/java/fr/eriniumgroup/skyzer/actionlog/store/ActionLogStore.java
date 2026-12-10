package fr.eriniumgroup.skyzer.actionlog.store;

import com.mojang.logging.LogUtils;
import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

/**
 * Fichiers du journal : {@code <racine>/<namespace>/<chemin>/<AAAA-MM-JJ>.dat} (segments ajoutés) et {@code .idx}
 * (une {@link IndexEntry} par segment). Le jour suit le fuseau du serveur. Les écritures et la purge sont
 * synchronisées ; la lecture ouvre ses propres canaux et tolère un segment en cours d'écriture ou tronqué.
 */
public class ActionLogStore {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Enregistrement et dimension où il a eu lieu. */
    public record Hit(String dimId, ActionRecord record) {}

    private record OpenDay(LocalDate day, FileChannel data, FileChannel index) implements AutoCloseable {
        @Override
        public void close() {
            try (FileChannel d = data; FileChannel i = index) {
                // fermeture des deux canaux
            } catch (IOException e) {
                LOGGER.warn("[skyzer_beyond] journal des actions : fermeture impossible : {}", e.toString());
            }
        }
    }

    private record DayFile(String dimId, Path index) {}

    private final Path root;
    private final ZoneId zone;
    private final Map<String, OpenDay> open = new HashMap<>();
    private final AtomicLong bytesWritten = new AtomicLong();

    public ActionLogStore(Path root) {
        this(root, ZoneId.systemDefault());
    }

    public ActionLogStore(Path root, ZoneId zone) {
        this.root = root;
        this.zone = zone;
    }

    public synchronized void append(String dimId, LocalDate day, long regionKey, List<ActionRecord> records)
            throws IOException {
        if (records.isEmpty()) {
            return;
        }
        try {
            OpenDay files = open(dimId, day);
            byte[] segment = Segment.encode(records);
            long offset = files.data().size();
            writeFully(files.data(), ByteBuffer.wrap(segment), offset);
            long min = Long.MAX_VALUE, max = Long.MIN_VALUE;
            for (ActionRecord r : records) {
                min = Math.min(min, r.time());
                max = Math.max(max, r.time());
            }
            ByteArrayOutputStream entry = new ByteArrayOutputStream(IndexEntry.BYTES);
            new IndexEntry(regionKey, offset, segment.length, min, max, records.size())
                    .write(new DataOutputStream(entry));
            writeFully(files.index(), ByteBuffer.wrap(entry.toByteArray()), files.index().size());
            bytesWritten.addAndGet(segment.length + IndexEntry.BYTES);
        } catch (IOException e) {
            // La réouverture retaillera un index interrompu au milieu d'une entrée.
            closeDay(dimId);
            throw e;
        }
    }

    private static void writeFully(FileChannel channel, ByteBuffer buffer, long position) throws IOException {
        while (buffer.hasRemaining()) {
            position += channel.write(buffer, position);
        }
    }

    private OpenDay open(String dimId, LocalDate day) throws IOException {
        OpenDay current = open.get(dimId);
        if (current != null && current.day().equals(day)) {
            return current;
        }
        closeDay(dimId);
        Path dir = directory(dimId);
        Files.createDirectories(dir);
        FileChannel data = FileChannel.open(dir.resolve(day + ".dat"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        FileChannel index;
        try {
            index = FileChannel.open(dir.resolve(day + ".idx"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            long whole = index.size() - index.size() % IndexEntry.BYTES;
            if (whole != index.size()) {
                index.truncate(whole);
            }
        } catch (IOException e) {
            data.close();
            throw e;
        }
        OpenDay files = new OpenDay(day, data, index);
        open.put(dimId, files);
        return files;
    }

    private void closeDay(String dimId) {
        OpenDay files = open.remove(dimId);
        if (files != null) {
            files.close();
        }
    }

    private Path directory(String dimId) throws IOException {
        int colon = dimId.indexOf(':');
        if (colon < 1) {
            throw new IOException("dimension invalide : " + dimId);
        }
        Path dir = root.resolve(dimId.substring(0, colon)).resolve(dimId.substring(colon + 1)).normalize();
        if (!dir.startsWith(root.normalize()) || dir.equals(root.normalize())) {
            throw new IOException("dimension invalide : " + dimId);
        }
        return dir;
    }

    public List<ActionRecord> read(StoreQuery q, int limit) throws IOException {
        return readHits(q, limit).stream().map(Hit::record).toList();
    }

    /** Les plus récents d'abord, au plus {@code limit}. Les jours sont lus du plus récent au plus ancien. */
    public List<Hit> readHits(StoreQuery q, int limit) throws IOException {
        List<Hit> out = new ArrayList<>();
        if (limit <= 0) {
            return out;
        }
        Comparator<Hit> newest = Comparator.<Hit>comparingLong(h -> h.record().time()).reversed();
        LocalDate first = dayOf(q.fromMillis()), last = dayOf(q.toMillis());
        NavigableMap<LocalDate, List<DayFile>> days = new TreeMap<>();
        for (Path index : files(".idx")) {
            LocalDate day = dayOfFile(index);
            String dimId = dimensionOf(index);
            if (day == null || dimId == null || day.isBefore(first) || day.isAfter(last)
                    || q.dimId() != null && !q.dimId().equals(dimId)) {
                continue;
            }
            days.computeIfAbsent(day, d -> new ArrayList<>()).add(new DayFile(dimId, index));
        }
        for (List<DayFile> day : days.descendingMap().values()) {
            for (DayFile file : day) {
                readDay(file, q, out, newest, limit);
            }
            if (out.size() >= limit) {
                break;
            }
        }
        out.sort(newest);
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }

    private void readDay(DayFile file, StoreQuery q, List<Hit> out, Comparator<Hit> newest, int limit) {
        String name = file.index().getFileName().toString();
        Path dataPath = file.index().resolveSibling(name.substring(0, name.length() - 4) + ".dat");
        try (FileChannel data = FileChannel.open(dataPath, StandardOpenOption.READ)) {
            byte[] index = Files.readAllBytes(file.index());
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(index));
            long size = data.size();
            for (int i = 0; i < index.length / IndexEntry.BYTES; i++) {
                IndexEntry e = IndexEntry.read(in);
                if (e.maxTime() < q.fromMillis() || e.minTime() > q.toMillis()
                        || q.regions() != null && !q.regions().contains(e.regionKey())) {
                    continue;
                }
                if (e.offset() < 0 || e.length() <= 0 || e.offset() + e.length() > size) {
                    LOGGER.debug("[skyzer_beyond] journal : segment incomplet ignoré dans {}", dataPath);
                    continue;
                }
                try {
                    ByteBuffer buffer = ByteBuffer.allocate(e.length());
                    while (buffer.hasRemaining()) {
                        if (data.read(buffer, e.offset() + buffer.position()) < 0) {
                            throw new IOException("fin de fichier");
                        }
                    }
                    for (ActionRecord r : Segment.decode(buffer.array())) {
                        if (r.time() >= q.fromMillis() && r.time() <= q.toMillis() && q.filter().test(r)) {
                            out.add(new Hit(file.dimId(), r));
                        }
                    }
                } catch (IOException ex) {
                    LOGGER.debug("[skyzer_beyond] journal : segment illisible ignoré dans {} : {}", dataPath, ex.toString());
                }
                // Mémoire bornée sur une recherche très large.
                if (out.size() > Math.max(limit * 2L, 1024L)) {
                    out.sort(newest);
                    out.subList(limit, out.size()).clear();
                }
            }
        } catch (NoSuchFileException e) {
            LOGGER.debug("[skyzer_beyond] journal : {} sans données", file.index());
        } catch (IOException e) {
            LOGGER.warn("[skyzer_beyond] journal : lecture de {} impossible : {}", file.index(), e.toString());
        }
    }

    /** Supprime les jours antérieurs à {@code today - retentionDays} ; rend le nombre de jours (par dimension) supprimés. */
    public synchronized int purge(LocalDate today, int retentionDays) throws IOException {
        LocalDate limit = today.minusDays(retentionDays);
        int removed = 0;
        for (Path index : files(".idx")) {
            LocalDate day = dayOfFile(index);
            if (day == null || !day.isBefore(limit)) {
                continue;
            }
            String dimId = dimensionOf(index);
            OpenDay current = dimId == null ? null : open.get(dimId);
            if (current != null && current.day().equals(day)) {
                closeDay(dimId);
            }
            Files.deleteIfExists(index.resolveSibling(day + ".dat"));
            Files.deleteIfExists(index);
            removed++;
        }
        return removed;
    }

    public long sizeOnDisk() {
        long total = 0;
        try {
            for (String suffix : new String[]{".dat", ".idx"}) {
                for (Path file : files(suffix)) {
                    total += Files.size(file);
                }
            }
        } catch (IOException e) {
            LOGGER.warn("[skyzer_beyond] journal : taille sur disque illisible : {}", e.toString());
        }
        return total;
    }

    /** Octets ajoutés depuis l'ouverture. */
    public long bytesWritten() {
        return bytesWritten.get();
    }

    public synchronized void close() {
        open.values().forEach(OpenDay::close);
        open.clear();
    }

    private List<Path> files(String suffix) throws IOException {
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> all = Files.walk(root)) {
            return all.filter(p -> p.getFileName().toString().endsWith(suffix) && Files.isRegularFile(p)).toList();
        }
    }

    private LocalDate dayOf(long millis) {
        return LocalDate.ofInstant(Instant.ofEpochMilli(millis), zone);
    }

    @Nullable
    private static LocalDate dayOfFile(Path file) {
        String name = file.getFileName().toString();
        try {
            return LocalDate.parse(name.substring(0, name.length() - 4));
        } catch (DateTimeException e) {
            return null;
        }
    }

    @Nullable
    private String dimensionOf(Path file) {
        Path relative = root.relativize(file.getParent());
        if (relative.getNameCount() < 2) {
            return null;
        }
        StringBuilder path = new StringBuilder(relative.getName(1).toString());
        for (int i = 2; i < relative.getNameCount(); i++) {
            path.append('/').append(relative.getName(i));
        }
        return relative.getName(0) + ":" + path;
    }
}
