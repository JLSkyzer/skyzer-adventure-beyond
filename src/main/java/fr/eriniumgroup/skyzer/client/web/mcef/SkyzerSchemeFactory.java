package fr.eriniumgroup.skyzer.client.web.mcef;

import com.cinemamod.mcef.ModScheme;
import fr.eriniumgroup.skyzer.client.web.WebPages;
import org.cef.browser.CefBrowser;
import org.cef.browser.CefFrame;
import org.cef.callback.CefSchemeHandlerFactory;
import org.cef.handler.CefResourceHandler;
import org.cef.network.CefRequest;

/**
 * Fabrique du schéma {@code mod://} (D1) : sert le domaine {@code skyzer_beyond} (pages, icônes, avatars) et délègue
 * tout autre domaine à {@link ModScheme} de MCEF, pour que WebDisplays et les autres mods gardent leur comportement.
 */
final class SkyzerSchemeFactory implements CefSchemeHandlerFactory {

    @Override
    public CefResourceHandler create(CefBrowser browser, CefFrame frame, String schemeName, CefRequest request) {
        String url = request.getURL();
        if (url != null && url.startsWith(WebPages.BASE)) {
            CefResourceHandler h = WebPages.route(url).map(SkyzerSchemeFactory::handlerFor).orElse(null);
            org.apache.logging.log4j.LogManager.getLogger("skyzer-web").debug("[web] scheme {} -> {}", url, h == null ? "refused" : h.getClass().getSimpleName());
            return h;
        }
        return new ModScheme(url);
    }

    private static CefResourceHandler handlerFor(WebPages.Route route) {
        if (route instanceof WebPages.Page p) {
            return new ClasspathResourceHandler(p.resourcePath());
        }
        if (route instanceof WebPages.Icon i) {
            return new IconResourceHandler(i);
        }
        if (route instanceof WebPages.Terrain t) {
            return new TerrainResourceHandler(t);
        }
        if (route instanceof WebPages.CrestImage c) {
            return new CrestResourceHandler(c);
        }
        return new AvatarResourceHandler((WebPages.Avatar) route);
    }
}
