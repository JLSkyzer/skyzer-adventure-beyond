package fr.eriniumgroup.skyzer.earlywindow;

import net.minecraftforge.fml.loading.ImmediateWindowProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

/** Le repli sur la fenêtre de Forge, sans GPU : la fenêtre et le délégué sont des doublures. */
class SkyzerWindowFallbackTest {

    private final List<String> calls = new ArrayList<>();
    private boolean failStart;
    private boolean failHandOff;
    private Throwable renderFailure;

    private final Backend backend = new Backend() {
        @Override
        public void start(String[] arguments, Path gameDir) {
            if (failStart) {
                throw new UnsatisfiedLinkError("pas de pilote");
            }
            calls.add("start");
        }

        @Override
        public Throwable failure() {
            return renderFailure;
        }

        @Override
        public void teardown() {
            calls.add("teardown");
        }

        @Override
        public long handOff(Supplier<String> title) {
            if (failHandOff) {
                throw new IllegalStateException("contexte perdu");
            }
            return 42;
        }

        @Override
        public void updateFramebufferSize(IntConsumer width, IntConsumer height) {
        }

        @Override
        public boolean positionWindow(IntConsumer width, IntConsumer height, IntConsumer x, IntConsumer y) {
            return true;
        }

        @Override
        public void tick(boolean handedOff) {
            calls.add("tick");
        }

        @Override
        public String glVersion() {
            return "4.6";
        }

        @Override
        public SharedScene scene() {
            return null;
        }
    };

    private final ImmediateWindowProvider forge = new ImmediateWindowProvider() {
        @Override
        public String name() {
            return "fmlearlywindow";
        }

        @Override
        public Runnable initialize(String[] arguments) {
            calls.add("forge.initialize");
            return () -> {};
        }

        @Override
        public void updateFramebufferSize(IntConsumer width, IntConsumer height) {
        }

        @Override
        public long setupMinecraftWindow(IntSupplier width, IntSupplier height, Supplier<String> title,
                                         LongSupplier monitor) {
            return 7;
        }

        @Override
        public boolean positionWindow(Optional<Object> monitor, IntConsumer width, IntConsumer height,
                                      IntConsumer x, IntConsumer y) {
            return true;
        }

        @Override
        public <T> Supplier<T> loadingOverlay(Supplier<?> mc, Supplier<?> reload,
                                              Consumer<Optional<Throwable>> onFinish, boolean fade) {
            return null;
        }

        @Override
        public void updateModuleReads(ModuleLayer layer) {
        }

        @Override
        public void periodicTick() {
            calls.add("forge.tick");
        }

        @Override
        public String getGLVersion() {
            return "3.2";
        }
    };

    private SkyzerWindow window(Path dir) {
        SkyzerWindow w = new SkyzerWindow(backend, () -> forge);
        w.initialize(new String[] {"--gameDir", dir.toString()});
        return w;
    }

    @Test
    void nomDuFournisseur() {
        assertEquals("skyzer_beyond", new SkyzerWindow(backend, () -> forge).name());
    }

    @Test
    void echecInitDelegueAForge(@TempDir Path dir) {
        failStart = true;
        SkyzerWindow w = window(dir);
        assertEquals(List.of("teardown", "forge.initialize"), calls);
        assertEquals("3.2", w.getGLVersion());
        assertTrue(SkyzerWindow.scene().isEmpty());
        assertEquals(7, w.setupMinecraftWindow(() -> 1, () -> 1, () -> "t", () -> 0L));
    }

    @Test
    void echecDuRenduRepliAuFilPrincipal(@TempDir Path dir) {
        SkyzerWindow w = window(dir);
        w.periodicTick();
        renderFailure = new IllegalStateException("fil de rendu");
        w.periodicTick();
        assertEquals(List.of("start", "tick", "teardown", "forge.initialize", "forge.tick"), calls);
    }

    @Test
    void passageAuJeuImpossibleDelegue(@TempDir Path dir) {
        failHandOff = true;
        SkyzerWindow w = window(dir);
        assertEquals(7, w.setupMinecraftWindow(() -> 1, () -> 1, () -> "t", () -> 0L));
        assertTrue(calls.contains("forge.initialize"));
    }

    @Test
    void passageNormal(@TempDir Path dir) {
        SkyzerWindow w = window(dir);
        assertEquals(42, w.setupMinecraftWindow(() -> 1, () -> 1, () -> "t", () -> 0L));
        assertEquals("4.6", w.getGLVersion());
    }
}
