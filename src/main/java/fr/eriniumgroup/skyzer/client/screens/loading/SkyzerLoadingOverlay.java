package fr.eriniumgroup.skyzer.client.screens.loading;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.client.screens.title.SkyzerTitleScreen;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.util.Mth;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Le chargement des ressources, avec la scène de la fenêtre anticipée. Même fin que l'overlay vanilla (erreurs,
 * rappel, initialisation de l'écran suivant) ; au moindre problème de dessin, l'overlay vanilla prend la suite.
 */
public final class SkyzerLoadingOverlay extends LoadingOverlay {

    private static final long FADE_MILLIS = 1000;

    private final Minecraft minecraft;
    private final ReloadInstance reload;
    private final Consumer<Optional<Throwable>> onFinish;
    private float progress;
    private long fadeStart = -1;

    private SkyzerLoadingOverlay(Minecraft minecraft, ReloadInstance reload, Consumer<Optional<Throwable>> onFinish) {
        super(minecraft, reload, onFinish, false);
        this.minecraft = minecraft;
        this.reload = reload;
        this.onFinish = onFinish;
    }

    /** Appelée par réflexion depuis le jar de service ; lève s'il n'a pas de scène (il prend alors le vanilla). */
    public static Supplier<LoadingOverlay> newInstance(Supplier<Minecraft> mc, Supplier<ReloadInstance> reload,
                                                       Consumer<Optional<Throwable>> onFinish, Object window) {
        return () -> {
            if (!EarlyBridge.isPresent()) {
                throw new IllegalStateException("pas de scène à reprendre");
            }
            return new SkyzerLoadingOverlay(mc.get(), reload.get(), onFinish);
        };
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = Util.getMillis();
        float uiAlpha = fadeStart < 0 ? 1 : 1 - (now - fadeStart) / (float) FADE_MILLIS;
        progress = Mth.clamp(progress * 0.95f + reload.getActualProgress() * 0.05f, 0, 1);
        try {
            g.flush();
            minecraft.getMainRenderTarget().bindWrite(true);
            if (!EarlyBridge.render(minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight(),
                    progress, Math.max(0, uiAlpha))) {
                throw new IllegalStateException("scène perdue");
            }
            RenderSystem.defaultBlendFunc();
        } catch (Throwable t) {
            fallBack(t);
            return;
        }
        if (fadeStart >= 0 && now - fadeStart >= FADE_MILLIS) {
            minecraft.setOverlay(null);
            if (!(minecraft.screen instanceof SkyzerTitleScreen && minecraft.level == null)) {
                EarlyBridge.release();
            }
            return;
        }
        if (fadeStart < 0 && reload.isDone()) {
            finish(g);
        }
    }

    private void finish(GuiGraphics g) {
        try {
            reload.checkExceptions();
            onFinish.accept(Optional.empty());
        } catch (Throwable t) {
            onFinish.accept(Optional.of(t));
        }
        fadeStart = Util.getMillis();
        if (minecraft.screen != null) {
            minecraft.screen.init(minecraft, g.guiWidth(), g.guiHeight());
        }
    }

    private void fallBack(Throwable cause) {
        SkyzerBeyond.LOGGER.warn("[skyzer_beyond] overlay de chargement abandonné, overlay vanilla", cause);
        try {
            // la scène ne servira plus : ses textures sont rendues
            EarlyBridge.release();
        } catch (RuntimeException | LinkageError e) {
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] scène de chargement mal libérée", e);
        }
        // le rappel de fin ne doit jamais partir deux fois
        minecraft.setOverlay(fadeStart >= 0 ? null : new LoadingOverlay(minecraft, reload, onFinish, false));
    }
}
