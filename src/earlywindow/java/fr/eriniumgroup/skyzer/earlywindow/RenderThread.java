package fr.eriniumgroup.skyzer.earlywindow;

import fr.eriniumgroup.skyzer.earlywindow.scene.EarlyScene;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GLCapabilities;

import java.util.function.IntSupplier;

import static org.lwjgl.glfw.GLFW.*;

/** Dessine la scène à 60 images par seconde tant que la fenêtre n'est pas passée au jeu. */
final class RenderThread extends Thread {

    private static final long FRAME_NANOS = 1_000_000_000L / 60;

    private final long window;
    private final GLCapabilities capabilities;
    private final EarlyScene scene;
    private final IntSupplier width;
    private final IntSupplier height;
    private final int failAfterFrames;
    private volatile boolean stop;
    private volatile Throwable failure;

    /** @param failAfterFrames essais du repli : lève après ce nombre d'images (0 : jamais) */
    RenderThread(long window, GLCapabilities capabilities, EarlyScene scene, IntSupplier width, IntSupplier height,
                 int failAfterFrames) {
        super("skyzer-earlywindow-render");
        setDaemon(true);
        this.window = window;
        this.capabilities = capabilities;
        this.scene = scene;
        this.width = width;
        this.height = height;
        this.failAfterFrames = failAfterFrames;
    }

    @Override
    public void run() {
        try {
            glfwMakeContextCurrent(window);
            GL.setCapabilities(capabilities);
            glfwSwapInterval(1);
            int frames = 0;
            while (!stop) {
                long begin = System.nanoTime();
                scene.draw(width.getAsInt(), height.getAsInt(), -1, 1);
                glfwSwapBuffers(window);
                if (failAfterFrames > 0 && ++frames >= failAfterFrames) {
                    throw new IllegalStateException("failure requested by -Dskyzer.earlywindow.fail=render");
                }
                long left = FRAME_NANOS - (System.nanoTime() - begin);
                if (left > 1_000_000L) {
                    Thread.sleep(left / 1_000_000L);
                }
            }
        } catch (Throwable t) {
            failure = t;
        } finally {
            glfwMakeContextCurrent(0L);
            GL.setCapabilities(null);
        }
    }

    Throwable failure() {
        return failure;
    }

    /** {@code true} si le fil a fini et rendu le contexte. */
    boolean stopAndJoin(long millis) {
        stop = true;
        try {
            join(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return !isAlive();
    }
}
