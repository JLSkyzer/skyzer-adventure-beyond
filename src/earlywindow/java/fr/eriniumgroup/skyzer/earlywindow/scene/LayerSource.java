package fr.eriniumgroup.skyzer.earlywindow.scene;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Calques de la scène : ceux du jar, remplaçables calque par calque par ceux du dossier
 * {@code config/skyzer_beyond/loading/}. Un remplacement refusé laisse le calque du jar et note pourquoi.
 */
public final class LayerSource {

    public static final String JAR_ROOT = "skyzer_loading/";
    private static final int MAX_SIDE = 4096;
    private static final long MAX_BYTES = 16L * 1024 * 1024;

    private final ClassLoader jar;
    private final Path overrides;
    private final SceneManifest manifest;
    private final List<String> warnings = new ArrayList<>();

    private LayerSource(Path gameDir, ClassLoader jar) {
        this.jar = jar;
        this.overrides = gameDir.resolve("config").resolve("skyzer_beyond").resolve("loading");
        this.manifest = readManifest();
    }

    public static LayerSource open(Path gameDir, ClassLoader jar) {
        return new LayerSource(gameDir, jar);
    }

    private SceneManifest readManifest() {
        Path file = overrides.resolve("manifest.json");
        if (Files.isRegularFile(file)) {
            try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                return SceneManifest.parse(r);
            } catch (IOException | RuntimeException e) {
                warnings.add("manifest.json de remplacement ignoré (" + file + ") : " + e.getMessage());
            }
        }
        try (InputStream in = jarStream("manifest.json");
             Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return SceneManifest.parse(r);
        } catch (IOException e) {
            throw new IllegalStateException("manifeste du jar illisible", e);
        }
    }

    public SceneManifest manifest() {
        return manifest;
    }

    public synchronized List<String> warnings() {
        return List.copyOf(warnings);
    }

    /** Le calque de remplacement s'il est acceptable, sinon celui du jar. */
    public InputStream open(String file) throws IOException {
        Path override = overrides.resolve("layers").resolve(file);
        if (Files.isRegularFile(override)) {
            String refusal = refusal(override);
            if (refusal == null) {
                return Files.newInputStream(override);
            }
            warn(file + " de remplacement ignoré : " + refusal);
        }
        return openDefault(file);
    }

    /** Le calque du jar, sans regarder le dossier de remplacement (PNG de remplacement indécodable). */
    public InputStream openDefault(String file) throws IOException {
        return jarStream("layers/" + file);
    }

    private synchronized void warn(String message) {
        warnings.add(message);
    }

    /** Raison du refus, lue dans l'en-tête IHDR sans décoder l'image ; {@code null} si le fichier convient. */
    private static String refusal(Path png) {
        try {
            if (Files.size(png) > MAX_BYTES) {
                return "plus de 16 Mio";
            }
            try (DataInputStream in = new DataInputStream(Files.newInputStream(png))) {
                if (in.readLong() != 0x89504E470D0A1A0AL) {
                    return "pas un PNG";
                }
                in.readInt();
                if (in.readInt() != 0x49484452) {
                    return "en-tête PNG invalide";
                }
                int w = in.readInt();
                int h = in.readInt();
                return w < 1 || h < 1 || w > MAX_SIDE || h > MAX_SIDE ? w + " x " + h + " (max " + MAX_SIDE + ")" : null;
            }
        } catch (IOException e) {
            return "illisible : " + e.getMessage();
        }
    }

    private InputStream jarStream(String name) throws IOException {
        InputStream in = jar.getResourceAsStream(JAR_ROOT + name);
        if (in == null) {
            throw new IOException("ressource absente du jar : " + JAR_ROOT + name);
        }
        return in;
    }
}
