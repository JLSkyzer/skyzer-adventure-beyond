package fr.eriniumgroup.skyzer.client.screens.title;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.client.screens.loading.EarlyBridge;
import fr.eriniumgroup.skyzer.client.screens.skin.MenuSkin;
import fr.eriniumgroup.skyzer.client.web.WebAvailability;
import fr.eriniumgroup.skyzer.client.web.WebFailure;
import fr.eriniumgroup.skyzer.client.web.WebScreen;
import fr.eriniumgroup.skyzer.screens.ScreensClientConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.ModListScreen;
import org.lwjgl.glfw.GLFW;

import java.io.Reader;
import java.util.List;

/**
 * L'accueil : une page locale qui rejoue la scène du chargement, sans serveur. La page ne reçoit ni adresse ni
 * lien : elle renvoie des indices, résolus ici dans la configuration locale. Sans image de la page, la scène
 * native reste, puis l'écran titre vanilla reprend la main. Maj + Échap y revient aussi, si la page ne répond plus.
 */
public final class SkyzerTitleScreen extends WebScreen {

    private final JsonObject init;
    private final List<AbstractButton> modButtons;
    private final List<TitleLinks.Link> links;
    private final TitleTransition transition = new TitleTransition(Util.getMillis());
    private boolean leaving;
    private boolean retired;

    private SkyzerTitleScreen(JsonObject init, List<AbstractButton> modButtons, List<TitleLinks.Link> links) {
        super("title", init, null);
        this.init = init;
        this.modButtons = modButtons;
        this.links = links;
        host().local(true);
    }

    static SkyzerTitleScreen create(TitleScreen vanilla) {
        Minecraft mc = Minecraft.getInstance();
        List<AbstractButton> buttons = ModButtonHarvester.harvest(vanilla, mc.getWindow().getGuiScaledWidth(),
                mc.getWindow().getGuiScaledHeight());
        List<TitleLinks.Link> links = TitleLinks.parse(ScreensClientConfig.LINKS.get());

        JsonObject init = new JsonObject();
        init.addProperty("sceneStartEpochMillis", System.currentTimeMillis() - EarlyBridge.elapsedMillis());
        init.addProperty("animations",
                EarlyBridge.animations(ScreensClientConfig.get(ScreensClientConfig.LOADING_ANIMATIONS)));
        init.add("manifest", manifest(mc));
        init.addProperty("serverVisible", ScreensClientConfig.get(ScreensClientConfig.SERVER_BUTTON)
                && !ScreensClientConfig.SERVER_ADDRESS.get().isBlank());
        init.addProperty("serverName", ScreensClientConfig.SERVER_NAME.get());
        JsonArray linkLabels = new JsonArray();
        links.forEach(l -> linkLabels.add(Component.translatable(l.labelKey()).getString()));
        init.add("links", linkLabels);
        JsonArray modLabels = new JsonArray();
        buttons.forEach(b -> modLabels.add(b.getMessage().getString()));
        init.add("modButtons", modLabels);
        return new SkyzerTitleScreen(init, buttons, links);
    }

    /** Retiré de l'affichage : sa vue est fermée pour de bon, il ne peut pas resservir. */
    boolean retired() {
        return retired;
    }

    /** Le même accueil avec une vue neuve. */
    SkyzerTitleScreen fresh() {
        return new SkyzerTitleScreen(init, modButtons, links);
    }

    @Override
    public void removed() {
        retired = true;
        super.removed();
    }

    /** Sortie de secours : navigateur mort, la page ne peint plus et Échap seul ne ferme pas l'accueil. */
    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE && (mods & GLFW.GLFW_MOD_SHIFT) != 0) {
            abandon("exit requested (Shift + Esc)");
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    /** La page ne peut rien charger elle-même ({@code connect-src 'none'}) : le manifeste lui est donné. */
    private static JsonObject manifest(Minecraft mc) {
        try (Reader reader = mc.getResourceManager()
                .openAsReader(SkyzerBeyond.id("html/title/manifest.json"))) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (Exception e) {
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] unreadable title manifest", e);
            return new JsonObject();
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = Util.getMillis();
        switch (transition.stage(now, pagePainted(), WebAvailability.isReady())) {
            case NATIVE -> drawScene(g);
            case CROSSFADE -> {
                drawScene(g);
                // la page est en alpha prémultiplié : les quatre composantes suivent le fondu
                float a = transition.pageAlpha(now);
                RenderSystem.setShaderColor(a, a, a, a);
                super.render(g, mouseX, mouseY, partialTick);
                g.flush();
                RenderSystem.setShaderColor(1, 1, 1, 1);
            }
            case PAGE -> {
                EarlyBridge.release();
                MenuSkin.scene(g, width, height); // visible le temps que la page charge ses images
                super.render(g, mouseX, mouseY, partialTick);
            }
            case UNAVAILABLE -> {
                drawScene(g);
                abandon("no frame from the page");
            }
        }
    }

    /** Tant que la page n'a pas peint, le fond est la scène (déjà dessinée par {@link #render}). */
    @Override
    protected void drawUnpaintedBackground(GuiGraphics g) {
        if (!EarlyBridge.isPresent()) {
            MenuSkin.scene(g, width, height);
        }
    }

    private void drawScene(GuiGraphics g) {
        g.flush();
        minecraft.getMainRenderTarget().bindWrite(true);
        boolean drawn = false;
        try {
            drawn = EarlyBridge.render(minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight(), -1, 0);
            RenderSystem.defaultBlendFunc();
        } catch (RuntimeException | LinkageError e) {
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] native scene dropped", e);
            EarlyBridge.release();
        }
        if (!drawn) {
            MenuSkin.scene(g, width, height);
        }
    }

    private void abandon(String reason) {
        if (leaving) {
            return;
        }
        leaving = true;
        TitleEvents.fail(reason);
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            if (mc.screen == this) {
                mc.setScreen(new TitleScreen());
            }
        });
    }

    @Override
    public void onFailure(WebFailure failure) {
        abandon(failure.name());
    }

    /** L'accueil ne se ferme pas. */
    @Override
    public void onClose() {
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onPageMessage(String action, JsonObject payload) {
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            if (mc.screen == this) {
                try {
                    act(mc, action, payload);
                } catch (RuntimeException e) {
                    SkyzerBeyond.LOGGER.warn("[skyzer_beyond] title action {} failed", action, e);
                }
            }
        });
    }

    /** Chaque écran ouvert d'ici a pour parent un écran titre neuf, que {@link TitleEvents} remplacera. */
    private void act(Minecraft mc, String action, JsonObject payload) {
        switch (action) {
            case "title.singleplayer" -> mc.setScreen(new SelectWorldScreen(new TitleScreen()));
            case "title.multiplayer" -> {
                if (mc.allowsMultiplayer()) {
                    mc.setScreen(mc.options.skipMultiplayerWarning
                            ? new JoinMultiplayerScreen(new TitleScreen()) : new SafetyScreen(new TitleScreen()));
                }
            }
            case "title.server" -> {
                String address = ScreensClientConfig.SERVER_ADDRESS.get().trim();
                if (mc.allowsMultiplayer() && !address.isEmpty()) {
                    ServerData data = new ServerData(ScreensClientConfig.SERVER_NAME.get(), address, false);
                    ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(address), data, false);
                }
            }
            case "title.options" -> mc.setScreen(new OptionsScreen(new TitleScreen(), mc.options));
            case "title.mods" -> mc.setScreen(new ModListScreen(new TitleScreen()));
            case "title.modButton" -> {
                int i = index(payload, modButtons.size());
                if (i >= 0) {
                    modButtons.get(i).onPress();
                }
            }
            case "title.link" -> {
                int i = index(payload, links.size());
                if (i >= 0) {
                    String url = links.get(i).url();
                    mc.setScreen(new ConfirmLinkScreen(ok -> {
                        if (ok) {
                            Util.getPlatform().openUri(url);
                        }
                        mc.setScreen(new TitleScreen());
                    }, url, true));
                }
            }
            case "title.copy" -> {
                int i = index(payload, links.size());
                if (i >= 0) {
                    mc.keyboardHandler.setClipboard(links.get(i).url());
                }
            }
            case "title.quit" -> mc.stop();
            default -> SkyzerBeyond.LOGGER.debug("[skyzer_beyond] unknown title action: {}", action);
        }
    }

    private static int index(JsonObject payload, int size) {
        try {
            int i = payload.get("index").getAsInt();
            return i >= 0 && i < size ? i : -1;
        } catch (RuntimeException e) {
            return -1;
        }
    }
}
