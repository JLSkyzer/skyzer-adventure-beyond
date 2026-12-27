package fr.eriniumgroup.skyzer.dev;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Capture des films de développement : le jeu en haut (1280 x 656), un bandeau de 64 pixels dessous avec la légende
 * et les valeurs lues en direct, à 10 images par seconde dans un dossier de PNG. Jamais empaquetée.
 */
public final class FilmCapture {

    private static final Logger LOG = LogManager.getLogger("skyzer-film");
    private static final int BANDEAU = 64;
    /** {@code -Dskyzer.film.fps=25} pour un plan où quelque chose bouge ; les images sont alors en JPEG, plus vite écrites. */
    private static final int FPS = Integer.getInteger("skyzer.film.fps", 10);
    private static final boolean JPEG = FPS > 10;
    private static final long INTERVALLE_NS = 1_000_000_000L / FPS;

    private final Path dossier;
    private final String titre;
    private final ThreadPoolExecutor ecrivains = new ThreadPoolExecutor(JPEG ? 6 : 3, JPEG ? 6 : 3, 0L, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(24), new ThreadPoolExecutor.CallerRunsPolicy());
    private final long debutNs = System.nanoTime();
    private long derniereNs;
    private int numero;
    private final FilmSoundtrack sons;

    public FilmCapture(Path dossier, String titre) throws IOException {
        this.dossier = dossier;
        this.titre = titre;
        Files.createDirectories(dossier);
        try (var s = Files.list(dossier)) {
            for (Path p : (Iterable<Path>) s::iterator) {
                if (p.getFileName().toString().matches("f\\d+\\.(png|jpg)")) {
                    Files.delete(p);
                }
            }
        }
        sons = new FilmSoundtrack(dossier.resolve("sons.csv"), debutNs);
    }

    public int images() {
        return numero;
    }

    /** Une image si 100 ms se sont écoulées depuis la précédente. */
    public void capturer(Minecraft mc, String legende, String valeurs) {
        long maintenant = System.nanoTime();
        if (derniereNs != 0 && maintenant - derniereNs < INTERVALLE_NS) {
            return;
        }
        derniereNs = derniereNs == 0 ? maintenant : derniereNs + INTERVALLE_NS;
        if (maintenant - derniereNs > 5 * INTERVALLE_NS) {
            derniereNs = maintenant;
        }
        long ecoule = (maintenant - debutNs) / 1_000_000_000L;
        int n = ++numero;
        sons.image(n);
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            int l = image.getWidth();
            int h = image.getHeight();
            int[] pixels = new int[l * h];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < l; x++) {
                    pixels[y * l + x] = image.getPixelRGBA(x, y);
                }
            }
            Path fichier = dossier.resolve(String.format(JPEG ? "f%05d.jpg" : "f%05d.png", n));
            ecrivains.execute(() -> ecrire(fichier, pixels, l, h, legende, valeurs, ecoule));
        }
    }

    private void ecrire(Path fichier, int[] abgr, int l, int h, String legende, String valeurs, long ecoule) {
        final int W = l, H = h + BANDEAU;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        int[] rgb = new int[abgr.length];
        for (int i = 0; i < abgr.length; i++) {
            int p = abgr[i];
            rgb[i] = ((p & 0xFF) << 16) | (p & 0xFF00) | ((p >> 16) & 0xFF);
        }
        img.setRGB(0, 0, l, h, rgb, 0, l);
        Graphics2D g = img.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int y0 = H - BANDEAU;
            g.setColor(new Color(0x14, 0x1B, 0x25));
            g.fillRect(0, y0, W, BANDEAU);
            g.setColor(new Color(0x1D, 0x9E, 0x75));
            g.fillRect(0, y0, W, 3);
            g.setFont(new Font("Segoe UI", Font.BOLD, 23));
            g.setColor(Color.WHITE);
            g.drawString(legende, 16, y0 + 28);
            g.setFont(new Font("Consolas", Font.PLAIN, 17));
            g.setColor(new Color(0xBF, 0xE3, 0xFF));
            g.drawString(valeurs, 16, y0 + 54);
            g.setFont(new Font("Segoe UI", Font.PLAIN, 15));
            g.setColor(new Color(0x9A, 0xA7, 0xB5));
            g.drawString(titre + " | " + String.format("%02d:%02d", ecoule / 60, ecoule % 60), W - 420, y0 + 24);
        } finally {
            g.dispose();
        }
        try {
            if (!JPEG) {
                ImageIO.write(img, "png", fichier.toFile());
                return;
            }
            var w = ImageIO.getImageWritersByFormatName("jpg").next();
            try (var out = ImageIO.createImageOutputStream(fichier.toFile())) {
                var p = w.getDefaultWriteParam();
                p.setCompressionMode(javax.imageio.ImageWriteParam.MODE_EXPLICIT);
                p.setCompressionQuality(0.94F);
                w.setOutput(out);
                w.write(null, new javax.imageio.IIOImage(img, null, null), p);
            } finally {
                w.dispose();
            }
        } catch (IOException ex) {
            LOG.error("[film] image non écrite : {}", fichier, ex);
        }
    }

    /** Attend que toutes les images en file soient écrites. */
    public void fermer() {
        sons.close();
        ecrivains.shutdown();
        try {
            ecrivains.awaitTermination(60, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
