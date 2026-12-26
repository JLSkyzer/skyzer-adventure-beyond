package fr.eriniumgroup.skyzer.crew.crest;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Un dessin de blason sans couleur : l'opacité, et la lumière ({@value #BASE} = la couleur choisie, moins = ombre, plus =
 * reflet). Lu d'un PNG de n'importe quelle couleur : sa teinte la plus présente sert de repère. Logique pure.
 */
public final class CrestMask {

    public static final int SIZE = 256;
    public static final int BASE = 128;
    public static final int MAX_BYTES = 512 * 1024;
    private static final int MAX_SIDE = 1024;

    private final int size;
    final byte[] alpha;
    final byte[] light;
    private volatile float[] depth;
    private final Map<Integer, CrestMask> scaled = new ConcurrentHashMap<>();

    private CrestMask(int size, byte[] alpha, byte[] light) {
        this.size = size;
        this.alpha = alpha;
        this.light = light;
    }

    public int size() {
        return size;
    }

    /** Lit un dessin. Refus par {@link IOException} dont le message dit pourquoi. */
    public static CrestMask read(byte[] png) throws IOException {
        if (png.length > MAX_BYTES) {
            throw new IOException("file larger than " + MAX_BYTES / 1024 + " KiB");
        }
        BufferedImage img = decode(png);
        int w = img.getWidth(), h = img.getHeight();
        int[] argb = img.getRGB(0, 0, w, h, null, 0, w);
        int reference = reference(argb);
        if (reference < 0) {
            throw new IOException("fully transparent image");
        }
        float[] a = new float[SIZE * SIZE], l = new float[SIZE * SIZE];
        double k = Math.max(w, h) / (double) SIZE, ox = (SIZE - w / k) / 2, oy = (SIZE - h / k) / 2;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                sample(argb, w, h, (x - ox) * k, (y - oy) * k, k, reference, a, l, y * SIZE + x);
            }
        }
        return of(SIZE, a, l);
    }

    private static BufferedImage decode(byte[] png) throws IOException {
        try (ImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(png))) {
            Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("png");
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                // les dimensions sont lues avant les pixels : une petite archive ne peut pas gonfler la mémoire
                if (reader.getWidth(0) > MAX_SIDE || reader.getHeight(0) > MAX_SIDE) {
                    throw new IOException("image larger than " + MAX_SIDE + " pixels");
                }
                return reader.read(0);
            } catch (RuntimeException e) {
                throw new IOException("unreadable PNG", e);
            } finally {
                reader.dispose();
            }
        }
    }

    private static int luma(int argb) {
        return (299 * (argb >> 16 & 255) + 587 * (argb >> 8 & 255) + 114 * (argb & 255)) / 1000;
    }

    /** La lumière médiane des pixels opaques : la couleur d'exemple. {@code -1} : image vide. */
    private static int reference(int[] argb) {
        int[] count = new int[256];
        int total = 0;
        for (int p : argb) {
            if (p >>> 24 > 127) {
                count[luma(p)]++;
                total++;
            }
        }
        for (int v = 0, seen = 0; v < 256 && total > 0; v++) {
            seen += count[v];
            if (seen * 2 >= total) {
                return Math.max(1, v);
            }
        }
        return -1;
    }

    /** Moyenne des pixels couverts par un pixel de sortie. */
    private static void sample(int[] argb, int w, int h, double sx, double sy, double k, int reference, float[] a, float[] l, int at) {
        int x0 = (int) Math.floor(sx), y0 = (int) Math.floor(sy);
        int x1 = Math.max(x0 + 1, (int) Math.ceil(sx + k)), y1 = Math.max(y0 + 1, (int) Math.ceil(sy + k));
        double alpha = 0, light = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                if (x < 0 || y < 0 || x >= w || y >= h) {
                    continue;
                }
                int p = argb[y * w + x], pa = p >>> 24, v = luma(p);
                alpha += pa;
                light += pa * (v <= reference ? BASE * (double) v / reference : BASE + 127.0 * (v - reference) / (255 - reference));
            }
        }
        a[at] = (float) (alpha / ((x1 - x0) * (y1 - y0)));
        l[at] = alpha > 0 ? (float) (light / alpha) : BASE;
    }

    private static CrestMask of(int size, float[] a, float[] l) {
        byte[] alpha = new byte[a.length], light = new byte[a.length];
        for (int i = 0; i < a.length; i++) {
            alpha[i] = (byte) Math.round(a[i]);
            light[i] = (byte) Math.round(l[i]);
        }
        return new CrestMask(size, alpha, light);
    }

    /** Distance de chaque pixel au bord, gardée : elle ne dépend pas des couleurs. */
    float[] depth() {
        float[] d = depth;
        if (d == null) {
            depth = d = CrestArt.depth(alpha, size);
        }
        return d;
    }

    /** Le même dessin plus petit ; {@code to} divise {@value #SIZE}. */
    CrestMask at(int to) {
        if (to == size) {
            return this;
        }
        return scaled.computeIfAbsent(to, n -> {
            int k = size / n;
            float[] a = new float[n * n], l = new float[n * n];
            for (int i = 0; i < a.length; i++) {
                double sa = 0, sl = 0;
                for (int y = i / n * k; y < (i / n + 1) * k; y++) {
                    for (int x = i % n * k; x < (i % n + 1) * k; x++) {
                        int pa = alpha[y * size + x] & 255;
                        sa += pa;
                        sl += pa * (light[y * size + x] & 255);
                    }
                }
                a[i] = (float) (sa / (k * k));
                l[i] = sa > 0 ? (float) (sl / sa) : BASE;
            }
            return of(n, a, l);
        });
    }

    /** Forme normalisée à envoyer aux clients : gris et opacité, {@value #SIZE} de côté. */
    public byte[] png() {
        int[] argb = new int[alpha.length];
        for (int i = 0; i < argb.length; i++) {
            argb[i] = (alpha[i] & 255) << 24 | (light[i] & 255) * 0x010101;
        }
        return CrestArt.png(argb, size);
    }

    /** Lit la forme de {@link #png()} : la lumière y est déjà réglée. */
    public static CrestMask readNormalized(byte[] png) throws IOException {
        BufferedImage img = decode(png);
        if (img.getWidth() != SIZE || img.getHeight() != SIZE) {
            throw new IOException("unexpected size");
        }
        int[] argb = img.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE);
        byte[] a = new byte[argb.length], l = new byte[argb.length];
        for (int i = 0; i < argb.length; i++) {
            a[i] = (byte) (argb[i] >>> 24);
            l[i] = (byte) (argb[i] & 255);
        }
        return new CrestMask(SIZE, a, l);
    }

    static byte[] encode(BufferedImage img) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (MemoryCacheImageOutputStream to = new MemoryCacheImageOutputStream(out)) {
            ImageIO.write(img, "png", to);
        } catch (IOException e) {
            throw new IllegalStateException(e); // en mémoire : ne peut pas arriver
        }
        return out.toByteArray();
    }
}
