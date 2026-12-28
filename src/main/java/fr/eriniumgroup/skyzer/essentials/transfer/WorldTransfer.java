package fr.eriniumgroup.skyzer.essentials.transfer;

import fr.eriniumgroup.skyzer.core.persistence.AtomicFiles;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Échange deux joueurs dans les fichiers d'un monde arrêté : ses données et ses fichiers à son nom, ceux des autres mods
 * compris. Tout est préparé et copié avant la première écriture. Les blocs et les animaux du monde ne sont pas touchés.
 */
final class WorldTransfer {

    /** Dossiers laissés tels quels : terrain, comptes du Sceau (chacun garde son mot de passe), journaux, copies. */
    private static final Set<String> SKIPPED = Set.of("region", "entities", "poi", "sceau", "actionlog", "economy", "transfers", "datapacks");
    private static final Set<String> TYPES = Set.of("dat", "nbt", "json", "snbt", "sain", "txt", "toml");
    private static final long MAX_BYTES = 256L << 20;

    private WorldTransfer() {}

    /** Rend le nombre de fichiers changés ; {@code backup} reçoit leur version d'avant. */
    static int run(Path world, UUID a, UUID b, Path backup) throws IOException {
        UuidSwap swap = new UuidSwap(a, b);
        Map<Path, byte[]> writes = new TreeMap<>();
        List<Path> touched = new ArrayList<>();
        Files.walkFileTree(world, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes at) {
                return !dir.equals(world) && SKIPPED.contains(dir.getFileName().toString()) ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes at) throws IOException {
                String name = file.getFileName().toString();
                if (at.size() == 0 || at.size() > MAX_BYTES || !TYPES.contains(name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT))) {
                    return FileVisitResult.CONTINUE;
                }
                byte[] raw = Files.readAllBytes(file);
                boolean zipped = raw.length > 2 && (raw[0] & 255) == 0x1f && (raw[1] & 255) == 0x8b;
                byte[] data = zipped ? unzip(raw) : raw;
                int changes = swap.apply(data);
                byte[] ascii = name.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                Path target = swap.apply(ascii) > 0 ? file.resolveSibling(new String(ascii, java.nio.charset.StandardCharsets.UTF_8)) : file;
                if (changes > 0 || !target.equals(file)) {
                    touched.add(file);
                    writes.put(target, zipped && changes > 0 ? zip(data) : changes > 0 ? data : raw);
                }
                return FileVisitResult.CONTINUE;
            }
        });
        for (Path f : touched) {
            Path copy = backup.resolve(world.relativize(f).toString());
            Files.createDirectories(copy.getParent());
            Files.copy(f, copy);
        }
        for (Map.Entry<Path, byte[]> w : writes.entrySet()) {
            AtomicFiles.writeBytes(w.getKey(), w.getValue());
        }
        for (Path f : touched) {
            if (!writes.containsKey(f)) {
                Files.delete(f);
            }
        }
        return touched.size();
    }

    private static byte[] unzip(byte[] raw) throws IOException {
        try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(raw))) {
            return in.readAllBytes();
        }
    }

    private static byte[] zip(byte[] data) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(data.length / 4 + 64);
        try (GZIPOutputStream z = new GZIPOutputStream(out)) {
            z.write(data);
        }
        return out.toByteArray();
    }
}
