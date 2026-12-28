package fr.eriniumgroup.skyzer.core.persistence;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.zip.GZIPOutputStream;

/**
 * Fichiers {@code <monde>/skyzer_beyond/<nom>.dat} : NBT compressé, écriture atomique. Un fichier illisible est mis
 * de côté ({@code .illisible-<date>}), jamais écrasé ni supprimé.
 */
final class SkyzerDataFiles {

    private SkyzerDataFiles() {}

    static Optional<CompoundTag> read(Path file) {
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try {
            CompoundTag root = NbtIo.readCompressed(file.toFile());
            if (root == null || !root.contains("data", Tag.TAG_COMPOUND)) {
                throw new IOException("root has no 'data' compound");
            }
            return Optional.of(root);
        } catch (Exception e) {
            Path aside = file.resolveSibling(file.getFileName() + ".illisible-" + System.currentTimeMillis());
            try {
                Files.move(file, aside);
            } catch (IOException io) {
                SkyzerBeyond.LOGGER.error("[skyzer_beyond] could not set {} aside", file, io);
            }
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] unreadable data set aside: {} ({})", file, e.toString());
            return Optional.empty();
        }
    }

    static void write(Path file, CompoundTag root) throws IOException {
        write(file, freeze(root));
    }

    /** NBT sans compression : rapide, sur le fil du serveur. */
    static byte[] freeze(CompoundTag root) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(8192);
        NbtIo.write(root, new DataOutputStream(out));
        return out.toByteArray();
    }

    static void write(Path file, byte[] frozen) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(frozen.length / 4 + 64);
        try (GZIPOutputStream zip = new GZIPOutputStream(out)) {
            zip.write(frozen);
        }
        AtomicFiles.writeBytes(file, out.toByteArray());
    }
}
