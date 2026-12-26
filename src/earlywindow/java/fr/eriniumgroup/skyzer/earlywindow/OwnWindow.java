package fr.eriniumgroup.skyzer.earlywindow;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import fr.eriniumgroup.skyzer.earlywindow.scene.EarlyScene;
import net.minecraftforge.fml.loading.FMLConfig;
import net.minecraftforge.fml.loading.ImmediateWindowHandler;
import net.minecraftforge.fml.loading.progress.StartupNotificationManager;
import org.lwjgl.glfw.Callbacks;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.system.Callback;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import static org.lwjgl.glfw.GLFW.*;

/**
 * Fenêtre GLFW ouverte comme celle de Forge ({@code DisplayWindow.initWindow} : mêmes réglages, même suite de
 * versions OpenGL) et qui montre la scène Skyzer dès sa première image.
 */
final class OwnWindow implements Backend {

    private static final int[][] GL_VERSIONS = {{4, 6}, {4, 5}, {4, 4}, {4, 3}, {4, 2}, {4, 1}, {4, 0}, {3, 3}, {3, 2}};
    private static final long GAME_FRAME_NANOS = 1_000_000_000L / 60;

    private final Consumer<String> log;
    private long window;
    private GLCapabilities capabilities;
    private EarlyScene scene;
    private RenderThread loop;
    private String glVersion = "3.2";
    private String title = "Minecraft*";
    private int width;
    private int height;
    private volatile int fbWidth;
    private volatile int fbHeight;
    private volatile int winWidth;
    private volatile int winHeight;
    private volatile int winX;
    private volatile int winY;
    private boolean handedOff;
    /** Le fil qui a reçu la fenêtre : seul à pouvoir y toucher ensuite (contexte OpenGL et GLFW). */
    private volatile Thread gameThread;
    private boolean drawFailed;
    private long nextFrame;

    OwnWindow(Consumer<String> log) {
        this.log = log;
    }

    @Override
    public void start(String[] arguments, Path gameDir) {
        long start = System.nanoTime();
        String fail = System.getProperty("skyzer.earlywindow.fail", "");
        if (fail.equals("init")) {
            throw new IllegalStateException("failure requested by -Dskyzer.earlywindow.fail=init");
        }
        String mcVersion = option(arguments, "--fml.mcVersion", "");
        title = "Minecraft* " + mcVersion;
        width = intOption(arguments, "--width", FMLConfig.getIntConfigValue(FMLConfig.ConfigValue.EARLY_WINDOW_WIDTH));
        height = intOption(arguments, "--height", FMLConfig.getIntConfigValue(FMLConfig.ConfigValue.EARLY_WINDOW_HEIGHT));
        boolean maximized = List.of(arguments).contains("--earlywindow.maximized")
                || FMLConfig.getBoolConfigValue(FMLConfig.ConfigValue.EARLY_WINDOW_MAXIMIZED);
        if (!glfwInit()) {
            throw new IllegalStateException("glfwInit failed");
        }
        long monitor = glfwGetPrimaryMonitor();
        GLFWVidMode mode = monitor == 0L ? null : glfwGetVideoMode(monitor);
        if (mode == null) {
            throw new IllegalStateException("no readable primary monitor");
        }
        window = create();
        glVersion = glfwGetWindowAttrib(window, GLFW_CONTEXT_VERSION_MAJOR) + "."
                + glfwGetWindowAttrib(window, GLFW_CONTEXT_VERSION_MINOR);
        int[] x = new int[1];
        int[] y = new int[1];
        glfwGetMonitorPos(monitor, x, y);
        glfwSetWindowPos(window, x[0] + (mode.width() - width) / 2, y[0] + (mode.height() - height) / 2);
        if (maximized) {
            glfwMaximizeWindow(window);
        }
        glfwSetFramebufferSizeCallback(window, (w, fw, fh) -> {
            if (fw > 0 && fh > 0) {
                fbWidth = fw;
                fbHeight = fh;
            }
        });
        glfwSetWindowPosCallback(window, (w, px, py) -> {
            winX = px;
            winY = py;
        });
        glfwSetWindowSizeCallback(window, (w, ww, wh) -> {
            if (ww > 0 && wh > 0) {
                winWidth = ww;
                winHeight = wh;
            }
        });
        glfwMakeContextCurrent(window);
        capabilities = GL.createCapabilities();
        // première image tout de suite : le fond de la scène, avant même ses calques
        GL32C.glClearColor(4 / 255f, 4 / 255f, 15 / 255f, 1f);
        GL32C.glClear(GL32C.GL_COLOR_BUFFER_BIT);
        glfwShowWindow(window);
        glfwSwapBuffers(window);
        glfwPollEvents();
        refreshGeometry();
        scene = EarlyScene.create(start, gameDir, animations(gameDir), log);
        scene.draw(fbWidth, fbHeight, -1, 1);
        glfwSwapBuffers(window);
        glfwMakeContextCurrent(0L);
        GL.setCapabilities(null);

        loop = new RenderThread(window, capabilities, scene, () -> fbWidth, () -> fbHeight,
                fail.equals("render") ? 60 : 0);
        loop.start();
        String forgeVersion = option(arguments, "--fml.forgeVersion", "");
        // comme Forge : ce message fait passer la barre à la découverte des mods
        StartupNotificationManager.modLoaderConsumer().ifPresent(c -> c.accept("Forge loading " + forgeVersion));
        log.accept("window " + width + "x" + height + ", GL " + glVersion + ", ready in "
                + (System.nanoTime() - start) / 1_000_000 + " ms");
    }

    /** Fenêtre cachée au meilleur profil OpenGL 3.2 à 4.6 core disponible. */
    private long create() {
        glfwGetError(null);
        glfwDefaultWindowHints();
        glfwWindowHint(GLFW_CLIENT_API, GLFW_OPENGL_API);
        glfwWindowHint(GLFW_CONTEXT_CREATION_API, GLFW_NATIVE_CONTEXT_API);
        glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
        glfwWindowHint(GLFW_RESIZABLE, GLFW_TRUE);
        glfwWindowHintString(GLFW_X11_CLASS_NAME, title);
        glfwWindowHintString(GLFW_X11_INSTANCE_NAME, title);
        List<String> skip = FMLConfig.getListConfigValue(FMLConfig.ConfigValue.EARLY_WINDOW_SKIP_GL_VERSIONS);
        for (int[] v : GL_VERSIONS) {
            if (skip.contains(v[0] + "." + v[1])) {
                continue;
            }
            glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, v[0]);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, v[1]);
            glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);
            glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT, GLFW_TRUE);
            long created = glfwCreateWindow(width, height, title, 0L, 0L);
            glfwGetError(null);
            if (created != 0L) {
                return created;
            }
        }
        throw new IllegalStateException("no OpenGL 3.2 to 4.6 core context");
    }

    private static boolean animations(Path gameDir) {
        Path file = gameDir.resolve("config").resolve("skyzer_beyond-client.toml");
        if (!Files.isRegularFile(file)) {
            return true;
        }
        try (CommentedFileConfig config = CommentedFileConfig.of(file)) {
            config.load();
            return !(config.get("screens.loadingAnimations") instanceof Boolean on) || on;
        } catch (RuntimeException e) {
            return true;
        }
    }

    private void refreshGeometry() {
        int[] a = new int[1];
        int[] b = new int[1];
        glfwGetWindowPos(window, a, b);
        winX = a[0];
        winY = b[0];
        glfwGetWindowSize(window, a, b);
        winWidth = a[0];
        winHeight = b[0];
        glfwGetFramebufferSize(window, a, b);
        fbWidth = a[0];
        fbHeight = b[0];
    }

    @Override
    public Throwable failure() {
        return loop == null ? null : loop.failure();
    }

    @Override
    public void teardown() {
        if (loop != null && !loop.stopAndJoin(5000)) {
            // le fil garde le contexte : on ne touche plus à la fenêtre, on la cache
            glfwHideWindow(window);
            window = 0L;
            scene = null;
        }
        loop = null;
        if (window == 0L) {
            return;
        }
        try {
            if (scene != null) {
                glfwMakeContextCurrent(window);
                GL.setCapabilities(capabilities);
                scene.close();
            }
        } finally {
            scene = null;
            glfwMakeContextCurrent(0L);
            GL.setCapabilities(null);
            Callbacks.glfwFreeCallbacks(window);
            glfwDestroyWindow(window);
            window = 0L;
        }
    }

    @Override
    public long handOff(Supplier<String> windowTitle) {
        ImmediateWindowHandler.updateProgress("Initializing Game Graphics");
        if (loop.stopAndJoin(30_000)) {
            glfwMakeContextCurrent(window);
            GL.setCapabilities(capabilities);
        } else {
            // contexte bloqué dans le fil de rendu : le jeu reçoit une fenêtre neuve plutôt que de ne pas démarrer
            log.accept("the render thread does not release the context: new window for the game, scene dropped");
            glfwHideWindow(window);
            Callbacks.glfwFreeCallbacks(window);
            scene = null;
            window = create();
            glfwShowWindow(window);
            glfwMakeContextCurrent(window);
            GL.createCapabilities();
        }
        glfwSetWindowTitle(window, windowTitle.get());
        glfwSwapInterval(0);
        // le jeu pose ses propres rappels
        free(glfwSetFramebufferSizeCallback(window, null));
        free(glfwSetWindowPosCallback(window, null));
        free(glfwSetWindowSizeCallback(window, null));
        refreshGeometry();
        handedOff = true;
        gameThread = Thread.currentThread();
        log.accept("window and context handed over to Minecraft");
        return window;
    }

    private static void free(Callback callback) {
        if (callback != null) {
            callback.free();
        }
    }

    @Override
    public void updateFramebufferSize(IntConsumer w, IntConsumer h) {
        w.accept(fbWidth);
        h.accept(fbHeight);
    }

    @Override
    public boolean positionWindow(IntConsumer w, IntConsumer h, IntConsumer x, IntConsumer y) {
        w.accept(winWidth);
        h.accept(winHeight);
        x.accept(winX);
        y.accept(winY);
        return true;
    }

    @Override
    public void tick(boolean afterHandOff) {
        // le chargeur de mods peut tiquer depuis un autre fil, qui n'a ni le contexte ni le droit de lire GLFW
        if (gameThread != null && Thread.currentThread() != gameThread) {
            return;
        }
        glfwPollEvents();
        if (!afterHandOff || drawFailed || scene == null || scene.closed()
                || System.nanoTime() < nextFrame) {
            return;
        }
        nextFrame = System.nanoTime() + GAME_FRAME_NANOS;
        try {
            int[] w = new int[1];
            int[] h = new int[1];
            glfwGetFramebufferSize(window, w, h);
            scene.render(w[0], h[0], -1, 1);
            glfwSwapBuffers(window);
        } catch (Throwable t) {
            // la fenêtre est au jeu : plus de repli possible, notre dessin s'arrête
            drawFailed = true;
            log.accept("drawing on the game thread stopped: " + t);
        }
    }

    @Override
    public String glVersion() {
        return glVersion;
    }

    @Override
    public SharedScene scene() {
        return handedOff && !drawFailed ? scene : null;
    }

    static String option(String[] arguments, String name, String fallback) {
        for (int i = 0; i + 1 < arguments.length; i++) {
            if (arguments[i].equals(name)) {
                return arguments[i + 1];
            }
        }
        return fallback;
    }

    private static int intOption(String[] arguments, String name, int fallback) {
        try {
            return Integer.parseInt(option(arguments, name, String.valueOf(fallback)));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
