package fr.eriniumgroup.skyzer.client.web.mcef;

import fr.eriniumgroup.skyzer.client.web.ItemIcons;
import fr.eriniumgroup.skyzer.client.web.WebPages;
import net.minecraft.client.Minecraft;
import org.cef.callback.CefCallback;
import org.cef.network.CefRequest;

/** Icône d'objet : rendue par le jeu sur son fil de rendu, remise à CEF quand elle est prête. */
final class IconResourceHandler extends BytesResourceHandler {

    private final WebPages.Icon icon;

    IconResourceHandler(WebPages.Icon icon) {
        this.icon = icon;
    }

    @Override
    public boolean processRequest(CefRequest request, CefCallback callback) {
        Minecraft.getInstance().tell(() -> {
            set(200, "image/png", ItemIcons.png(icon), "max-age=3600");
            callback.Continue();
        });
        return true;
    }
}
