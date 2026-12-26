package fr.eriniumgroup.skyzer.earlywindow.scene;

import fr.eriniumgroup.skyzer.earlywindow.SharedScene;
import net.minecraftforge.fml.loading.progress.ProgressMeter;
import net.minecraftforge.fml.loading.progress.StartupNotificationManager;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

import static org.lwjgl.opengl.GL32C.*;

/**
 * La scène : calques animés, barre au dégradé, textes. Créée et dessinée sur le fil qui détient le contexte ; les
 * PNG sont décodés à part et envoyés au GPU quelques-uns par image, pour que la fenêtre ne se fige jamais.
 */
public final class EarlyScene implements SharedScene {

    private static final long UPLOAD_BUDGET_NANOS = 6_000_000L;

    private record Decoded(int index, int width, int height, ByteBuffer pixels) {}

    private final long startNanos;
    private final boolean animations;
    private final Consumer<String> log;
    private final LayerSource source;
    private final SceneManifest manifest;
    private final EarlyTexts texts;
    private final ProgressReader progress = new ProgressReader();
    private final ShaderProgram layers;
    private final ShaderProgram bar;
    private final GlQuad quad;
    private final FontAtlas font;
    private final int[] textures;
    private final int[][] sizes;
    private final ConcurrentLinkedQueue<Decoded> decoded = new ConcurrentLinkedQueue<>();
    private volatile boolean closed;
    private boolean progressFailed;

    private EarlyScene(long startNanos, Path gameDir, boolean animations, Consumer<String> log) {
        this.startNanos = startNanos;
        this.animations = animations;
        this.log = log;
        ClassLoader jar = EarlyScene.class.getClassLoader();
        source = LayerSource.open(gameDir, jar);
        manifest = source.manifest();
        texts = EarlyTexts.load(jar, EarlyTexts.language(gameDir));
        layers = new ShaderProgram("layer.vert", "layer.frag");
        bar = new ShaderProgram("layer.vert", "bar.frag");
        quad = new GlQuad();
        font = new FontAtlas();
        textures = new int[manifest.layers().size()];
        sizes = new int[textures.length][];
    }

    /** Fil GL. Un shader ou une police refusés lèvent : l'appelant se replie sur la fenêtre de Forge. */
    public static EarlyScene create(long startNanos, Path gameDir, boolean animations, Consumer<String> log) {
        EarlyScene scene = new EarlyScene(startNanos, gameDir, animations, log);
        scene.source.warnings().forEach(log);
        Thread decoder = new Thread(scene::decodeAll, "skyzer-earlywindow-png");
        decoder.setDaemon(true);
        decoder.start();
        return scene;
    }

    // ---------------------------------------------------------------- décodage et envoi

    private void decodeAll() {
        for (int i = 0; i < manifest.layers().size() && !closed; i++) {
            String file = manifest.layers().get(i).file();
            try {
                Decoded image = decode(i, source.open(file));
                if (image == null) {
                    log.accept(file + " cannot be decoded: using the layer from the jar");
                    image = decode(i, source.openDefault(file));
                }
                if (image == null) {
                    log.accept("missing layer: " + file);
                } else {
                    decoded.add(image);
                }
            } catch (Throwable t) {
                log.accept("layer " + file + " ignored: " + t);
            }
        }
        source.warnings().forEach(log);
        if (closed) {
            freeDecoded();
        }
    }

    private static Decoded decode(int index, InputStream stream) throws IOException {
        byte[] bytes;
        try (InputStream in = stream) {
            bytes = in.readAllBytes();
        }
        ByteBuffer file = MemoryUtil.memAlloc(bytes.length).put(bytes).flip();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer w = stack.mallocInt(1);
            IntBuffer h = stack.mallocInt(1);
            IntBuffer channels = stack.mallocInt(1);
            ByteBuffer pixels = STBImage.stbi_load_from_memory(file, w, h, channels, 4);
            if (pixels == null) {
                return null;
            }
            premultiply(pixels);
            return new Decoded(index, w.get(0), h.get(0), pixels);
        } finally {
            MemoryUtil.memFree(file);
        }
    }

    /** Alpha prémultiplié : le filtrage ne borde pas les formes de noir. */
    private static void premultiply(ByteBuffer p) {
        for (int i = 0; i + 3 < p.limit(); i += 4) {
            int a = p.get(i + 3) & 0xFF;
            if (a != 255) {
                for (int c = 0; c < 3; c++) {
                    p.put(i + c, (byte) (((p.get(i + c) & 0xFF) * a + 127) / 255));
                }
            }
        }
    }

    private void upload() {
        long deadline = System.nanoTime() + UPLOAD_BUDGET_NANOS;
        Decoded d;
        while ((d = decoded.poll()) != null) {
            int id = glGenTextures();
            glBindTexture(GL_TEXTURE_2D, id);
            PixelUnpack unpack = PixelUnpack.neutral();
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, d.width(), d.height(), 0, GL_RGBA, GL_UNSIGNED_BYTE, d.pixels());
            unpack.restore();
            STBImage.stbi_image_free(d.pixels());
            glGenerateMipmap(GL_TEXTURE_2D);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
            textures[d.index()] = id;
            sizes[d.index()] = new int[] {d.width(), d.height()};
            if (System.nanoTime() >= deadline) {
                return;
            }
        }
    }

    private void freeDecoded() {
        Decoded d;
        while ((d = decoded.poll()) != null) {
            STBImage.stbi_image_free(d.pixels());
        }
    }

    // ---------------------------------------------------------------- dessin

    @Override
    public long elapsedMillis() {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }

    @Override
    public boolean animations() {
        return animations;
    }

    /** Vrai une fois libérée : plus rien à dessiner. */
    public boolean closed() {
        return closed;
    }

    @Override
    public void render(int width, int height, float resourcesProgress, float uiAlpha) {
        if (closed) {
            return;
        }
        GlStateGuard state = GlStateGuard.save();
        try {
            draw(width, height, resourcesProgress, uiAlpha);
        } finally {
            state.restore();
        }
    }

    /** Dessin sans sauvegarde de l'état : pour le fil de rendu, seul maître de son contexte. */
    public void draw(int width, int height, float resourcesProgress, float uiAlpha) {
        if (closed || width <= 0 || height <= 0) {
            return;
        }
        glActiveTexture(GL_TEXTURE0);
        upload();
        long now = elapsedMillis();
        readProgress(now);
        if (resourcesProgress >= 0) {
            progress.resources(resourcesProgress);
        }
        glViewport(0, 0, width, height);
        glDisable(GL_DEPTH_TEST);
        glDisable(GL_CULL_FACE);
        glDisable(GL_SCISSOR_TEST);
        glEnable(GL_BLEND);
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        glClearColor(4 / 255f, 4 / 255f, 15 / 255f, 1f);
        glClear(GL_COLOR_BUFFER_BIT);
        drawLayers(width, height, now);
        float alpha = Math.max(0, Math.min(1, uiAlpha));
        if (alpha > 0) {
            drawBar(width, height, alpha);
            drawTexts(width, height, now, alpha);
        }
        glUseProgram(0);
        glBindVertexArray(0);
        glBindTexture(GL_TEXTURE_2D, 0);
    }

    private void readProgress(long now) {
        if (progressFailed) {
            return;
        }
        try {
            List<ProgressReader.Snapshot> meters = new ArrayList<>();
            for (ProgressMeter m : StartupNotificationManager.getCurrentProgress()) {
                String label = m.label() == null || m.label().getText() == null ? "" : m.label().getText();
                meters.add(new ProgressReader.Snapshot(m.name(), label, m.current(), m.steps()));
            }
            List<String> messages = StartupNotificationManager.getMessages().stream()
                    .map(m -> m.message().getText()).toList();
            progress.update(meters, messages, now);
        } catch (Throwable t) {
            // la barre se fige : jamais de quoi arrêter le jeu
            progressFailed = true;
            log.accept("could not read FML progress: " + t);
        }
    }

    private void drawLayers(int width, int height, long now) {
        double s = Math.max(width / (double) manifest.size()[0], height / (double) manifest.size()[1]);
        float cw = (float) (manifest.size()[0] * s);
        float ch = (float) (manifest.size()[1] * s);
        float ox = (width - cw) / 2;
        float oy = (height - ch) / 2;
        layers.use();
        glUniform2f(layers.uniform("uScreen"), width, height);
        glUniform1i(layers.uniform("uTex"), 0);
        glUniform1i(layers.uniform("uMode"), 0);
        glUniform4f(layers.uniform("uUv"), 0, 0, 1, 1);
        for (int i = 0; i < textures.length; i++) {
            if (textures[i] == 0) {
                continue;
            }
            SceneManifest.Anim anim = manifest.layers().get(i).anim();
            LayerAnimator.LayerState state = LayerAnimator.at(anim, now, width, height, animations);
            if (!state.visible()) {
                continue;
            }
            float a = (float) state.alpha();
            glUniform4f(layers.uniform("uColor"), a, a, a, a);
            float x = ox;
            float y = oy;
            float w = cw;
            float h = ch;
            float pivotX = 0;
            float pivotY = 0;
            float angle = (float) Math.toRadians(state.rotationDeg());
            if (anim.type().equals("shooting_star")) {
                w = sizes[i][0] * width / 2560f;
                h = sizes[i][1] * width / 2560f;
                pivotX = (float) state.offsetX();
                pivotY = (float) state.offsetY();
                x = pivotX - w / 2;
                y = pivotY - h / 2;
            } else if (anim.type().equals("rotate")) {
                pivotX = ox + (float) anim.from()[0] * cw;
                pivotY = oy + (float) anim.from()[1] * ch;
            } else if (anim.type().equals("drift")) {
                // légèrement agrandi autour du bas : la dérive ne découvre jamais les bords
                float k = 1 + 2 * (float) anim.amplitude() / 2560f;
                w = cw * k;
                h = ch * k;
                x = ox - (w - cw) / 2 + (float) state.offsetX();
                y = oy - (h - ch);
            }
            glUniform4f(layers.uniform("uRect"), x, y, w, h);
            glUniform2f(layers.uniform("uPivot"), pivotX, pivotY);
            glUniform1f(layers.uniform("uAngle"), angle);
            glBindTexture(GL_TEXTURE_2D, textures[i]);
            quad.draw();
        }
    }

    private void drawBar(int width, int height, float alpha) {
        SceneManifest.Bar b = manifest.bar();
        float w = (float) (width * b.width());
        float h = Math.max(3, (float) (height * b.height()));
        bar.use();
        glUniform2f(bar.uniform("uScreen"), width, height);
        glUniform4f(bar.uniform("uRect"), (width - w) / 2, (float) (height * b.y()), w, h);
        glUniform4f(bar.uniform("uUv"), 0, 0, 1, 1);
        glUniform2f(bar.uniform("uPivot"), 0, 0);
        glUniform1f(bar.uniform("uAngle"), 0);
        glUniform1f(bar.uniform("uFill"), (float) progress.fraction());
        glUniform1f(bar.uniform("uAlpha"), alpha);
        quad.draw();
    }

    private void drawTexts(int width, int height, long now, float alpha) {
        layers.use();
        glUniform1i(layers.uniform("uMode"), 1);
        glUniform2f(layers.uniform("uPivot"), 0, 0);
        glUniform1f(layers.uniform("uAngle"), 0);
        float small = Math.max(13, height * 0.028f);
        float barY = (float) (height * manifest.bar().y());

        String phase = texts.get("skyzer_beyond.loading.phase." + progress.phase().name().toLowerCase(java.util.Locale.ROOT));
        color(0xFFC9A8, alpha);
        font.draw(phase, width / 2f, barY - small * 0.6f, small, layers, quad);
        color(0x8B949E, alpha);
        font.draw(progress.detail(), width / 2f, barY + small * 1.7f, small * 0.85f, layers, quad);

        List<String> quotes = texts.quotes();
        if (quotes.isEmpty()) {
            return;
        }
        long interval = manifest.quotes().intervalMillis();
        String quote = quotes.get(QuoteRotator.index(now, interval, quotes.size()));
        color(0xE8EEFC, alpha * (float) QuoteRotator.alpha(now, interval));
        float px = Math.max(14, height * 0.030f);
        float y = (float) (height * manifest.quotes().y()) + px * 0.35f;
        for (String line : wrap(quote, px, width * 0.9f)) {
            font.draw(line, width / 2f, y, px, layers, quad);
            y += px * 1.3f;
        }
    }

    private List<String> wrap(String text, float px, float max) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && font.width(next, px) > max) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(next);
            }
        }
        lines.add(line.toString());
        return lines;
    }

    private void color(int rgb, float alpha) {
        glUniform4f(layers.uniform("uColor"), ((rgb >> 16) & 0xFF) / 255f * alpha, ((rgb >> 8) & 0xFF) / 255f * alpha,
                (rgb & 0xFF) / 255f * alpha, alpha);
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        freeDecoded();
        GlStateGuard state = GlStateGuard.save();
        try {
            for (int i = 0; i < textures.length; i++) {
                if (textures[i] != 0) {
                    glDeleteTextures(textures[i]);
                    textures[i] = 0;
                }
            }
            font.delete();
            quad.delete();
            layers.delete();
            bar.delete();
        } finally {
            state.restore();
        }
    }
}
