package fr.eriniumgroup.skyzer.client.web;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;

/**
 * Message natif quand le navigateur du jeu manque (§14 bis, §3.2) : jamais une version native d'un écran, seulement
 * ce message. Bouton « Se déconnecter » si {@code disconnect} est fourni (cas du Sceau), sinon « Retour ».
 */
public final class WebUnavailableScreen extends Screen {

    @Nullable
    private final Screen parent;
    private final WebFailure reason;
    @Nullable
    private final Runnable disconnect;

    public WebUnavailableScreen(@Nullable Screen parent, WebFailure reason, @Nullable Runnable disconnect) {
        super(Component.translatable("skyzer_beyond.web.unavailable.title"));
        this.parent = parent;
        this.reason = reason;
        this.disconnect = disconnect;
    }

    @Override
    protected void init() {
        boolean quit = disconnect != null;
        addRenderableWidget(Button.builder(
                        Component.translatable(quit ? "skyzer_beyond.web.unavailable.disconnect" : "skyzer_beyond.web.unavailable.back"),
                        b -> {
                            if (quit) {
                                disconnect.run();
                            } else {
                                minecraft.setScreen(parent);
                            }
                        })
                .bounds(width / 2 - 75, height / 2 + 40, 150, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, height / 2 - 40, 0xFFFFFF);
        g.drawCenteredString(font, Component.translatable("skyzer_beyond.web.unavailable.body"), width / 2, height / 2 - 20, 0xBFC7D1);
        g.drawCenteredString(font, Component.translatable(reason.translationKey()), width / 2, height / 2, 0xEF4444);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return disconnect == null;
    }

    @Override
    public void onClose() {
        if (disconnect == null) {
            minecraft.setScreen(parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
