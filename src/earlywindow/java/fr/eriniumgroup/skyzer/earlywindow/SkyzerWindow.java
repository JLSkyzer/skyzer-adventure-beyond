package fr.eriniumgroup.skyzer.earlywindow;

import net.minecraftforge.fml.earlydisplay.DisplayWindow;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.loading.ImmediateWindowProvider;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Fournisseur de la fenêtre anticipée {@code skyzer_beyond} (§13.1). Règle absolue : il n'empêche jamais le jeu de
 * démarrer. Avant le passage de la fenêtre au jeu, toute panne délègue à la fenêtre de Forge ; après, le dessin
 * s'arrête ou l'overlay vanilla prend la suite.
 */
public final class SkyzerWindow implements ImmediateWindowProvider {

    public static final String NAME = "skyzer_beyond";
    private static final String MOD_OVERLAY = "fr.eriniumgroup.skyzer.client.screens.loading.SkyzerLoadingOverlay";
    private static final String VANILLA_OVERLAY = "net.minecraftforge.client.loading.NoVizFallback";

    private static volatile SkyzerWindow current;

    private final EarlyLog journal = new EarlyLog();
    private final Backend backend;
    private final Supplier<ImmediateWindowProvider> fallback;
    private String[] arguments = new String[0];
    private ImmediateWindowProvider delegate;
    private ModuleLayer gameLayer;
    private boolean handedOff;

    /** Construit par {@code ServiceLoader}. */
    public SkyzerWindow() {
        EarlyLog log = journal;
        this.backend = new OwnWindow(log::write);
        this.fallback = DisplayWindow::new;
    }

    SkyzerWindow(Backend backend, Supplier<ImmediateWindowProvider> fallback) {
        this.backend = backend;
        this.fallback = fallback;
    }

    /** La scène, pour le mod : vide si la fenêtre est celle de Forge ou pas encore passée au jeu. */
    public static Optional<SharedScene> scene() {
        SkyzerWindow w = current;
        return w == null || w.delegate != null || !w.handedOff ? Optional.empty() : Optional.ofNullable(w.backend.scene());
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Runnable initialize(String[] args) {
        current = this;
        arguments = args.clone();
        try {
            Path gameDir = gameDir(args);
            journal.open(gameDir);
            backend.start(arguments, gameDir);
        } catch (Throwable t) {
            journal.write("initialisation impossible : " + t);
            delegateToForge();
        }
        return this::periodicTick;
    }

    private static Path gameDir(String[] args) {
        String dir = OwnWindow.option(args, "--gameDir", null);
        if (dir != null) {
            return Path.of(dir);
        }
        try {
            return FMLPaths.GAMEDIR.get();
        } catch (RuntimeException e) {
            return Path.of(".");
        }
    }

    private void delegateToForge() {
        journal.write("delegating to Forge (repli sur la fenêtre de Forge)");
        try {
            backend.teardown();
        } catch (Throwable t) {
            journal.write("fenêtre Skyzer mal défaite : " + t);
        }
        ImmediateWindowProvider forge = fallback.get();
        // une panne ici serait celle de Forge lui-même : elle remonte comme sans nous
        forge.initialize(arguments);
        delegate = forge;
        if (gameLayer != null) {
            forge.updateModuleReads(gameLayer);
        }
    }

    /** Le fil de rendu a échoué avant le passage au jeu : repli, depuis le fil principal seulement. */
    private void fallBackIfRenderFailed() {
        if (delegate == null && !handedOff && backend.failure() != null) {
            journal.write("échec du fil de rendu : " + backend.failure());
            delegateToForge();
        }
    }

    @Override
    public void periodicTick() {
        fallBackIfRenderFailed();
        if (delegate != null) {
            delegate.periodicTick();
            return;
        }
        try {
            backend.tick(handedOff);
        } catch (Throwable t) {
            journal.write("tic de fenêtre : " + t);
        }
    }

    @Override
    public void updateFramebufferSize(IntConsumer width, IntConsumer height) {
        if (delegate != null) {
            delegate.updateFramebufferSize(width, height);
        } else {
            backend.updateFramebufferSize(width, height);
        }
    }

    @Override
    public long setupMinecraftWindow(IntSupplier width, IntSupplier height, Supplier<String> title,
                                     LongSupplier monitor) {
        fallBackIfRenderFailed();
        if (delegate == null) {
            try {
                long window = backend.handOff(title);
                handedOff = true;
                return window;
            } catch (Throwable t) {
                journal.write("passage au jeu impossible : " + t);
                delegateToForge();
            }
        }
        return delegate.setupMinecraftWindow(width, height, title, monitor);
    }

    @Override
    public boolean positionWindow(Optional<Object> monitor, IntConsumer width, IntConsumer height, IntConsumer x,
                                  IntConsumer y) {
        return delegate != null ? delegate.positionWindow(monitor, width, height, x, y)
                : backend.positionWindow(width, height, x, y);
    }

    @Override
    public void updateModuleReads(ModuleLayer layer) {
        fallBackIfRenderFailed();
        gameLayer = layer;
        if (delegate != null) {
            delegate.updateModuleReads(layer);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> Supplier<T> loadingOverlay(Supplier<?> minecraft, Supplier<?> reload,
                                          Consumer<Optional<Throwable>> onFinish, boolean fade) {
        if (delegate != null) {
            return delegate.loadingOverlay(minecraft, reload, onFinish, fade);
        }
        return () -> {
            try {
                Supplier<T> own = (Supplier<T>) staticMethod("skyzer_beyond", MOD_OVERLAY, "newInstance")
                        .invoke(null, minecraft, reload, onFinish, this);
                T overlay = own.get();
                journal.write("overlay de chargement du mod");
                return overlay;
            } catch (Throwable t) {
                Throwable cause = t instanceof InvocationTargetException && t.getCause() != null ? t.getCause() : t;
                journal.write("overlay du mod indisponible, overlay vanilla : " + cause);
                return vanillaOverlay(minecraft, reload, onFinish, fade);
            }
        };
    }

    @SuppressWarnings("unchecked")
    private <T> T vanillaOverlay(Supplier<?> minecraft, Supplier<?> reload, Consumer<Optional<Throwable>> onFinish,
                                 boolean fade) {
        try {
            return ((Supplier<T>) staticMethod("forge", VANILLA_OVERLAY, "loadingOverlay")
                    .invoke(null, minecraft, reload, onFinish, fade)).get();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("overlay vanilla introuvable", e);
        }
    }

    private Method staticMethod(String module, String type, String name) throws ReflectiveOperationException {
        if (gameLayer == null) {
            throw new IllegalStateException("couche du jeu inconnue");
        }
        Class<?> found = gameLayer.findModule(module).map(m -> Class.forName(m, type)).orElse(null);
        // un module nommé autrement que prévu ne doit pas empêcher le démarrage : on cherche la classe partout
        for (Module other : gameLayer.modules()) {
            if (found != null) {
                break;
            }
            found = Class.forName(other, type);
        }
        if (found == null) {
            throw new ClassNotFoundException(type);
        }
        for (Method method : found.getMethods()) {
            if (Modifier.isStatic(method.getModifiers()) && method.getName().equals(name)) {
                return method;
            }
        }
        throw new NoSuchMethodException(type + "." + name);
    }

    @Override
    public String getGLVersion() {
        return delegate != null ? delegate.getGLVersion() : backend.glVersion();
    }
}
