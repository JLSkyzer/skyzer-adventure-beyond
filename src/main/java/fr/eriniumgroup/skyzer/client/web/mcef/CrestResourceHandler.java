package fr.eriniumgroup.skyzer.client.web.mcef;

import fr.eriniumgroup.skyzer.client.web.CrestImages;
import fr.eriniumgroup.skyzer.client.web.WebPages;
import org.cef.callback.CefCallback;
import org.cef.network.CefRequest;

/** Blason d'Équipage, peint par {@link CrestImages}. */
final class CrestResourceHandler extends BytesResourceHandler {

    private final WebPages.CrestImage image;

    CrestResourceHandler(WebPages.CrestImage image) {
        this.image = image;
    }

    @Override
    public boolean processRequest(CefRequest request, CefCallback callback) {
        set(200, "image/png", CrestImages.png(image), "no-store");
        callback.Continue();
        return true;
    }
}
