package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

/** Écran web par défaut : une page du cadre commun, l'état du serveur, rien de plus. */
public class PageWebScreen extends WebScreen {

    public PageWebScreen(String screen, JsonObject init, @Nullable BlockPos pos) {
        super(screen, init, pos);
    }

    @Override
    protected double pageScale() {
        return WebPageHost.pageScale();
    }

    /** Tant que la page n'est pas prête, on voit encore le jeu. */
    @Override
    protected void drawUnpaintedBackground(GuiGraphics g) {}

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        clearWidgets();
        super.render(g, mouseX, mouseY, partialTick);
        host().drawTooltip(g, mouseX, mouseY);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (!host().pageFocused()) {
            if (host().lookUp(key, scan)) {
                return true;
            }
            // comme tout écran du jeu ; la touche qui l'ouvre le referme aussi
            if (minecraft.options.keyInventory.matches(key, scan) || ScreenKeys.opens(screenId(), key, scan)) {
                if (!host().escape()) {
                    onClose();
                }
                return true;
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void onClose() {
        WebOrigin.leave(host());
    }
}
