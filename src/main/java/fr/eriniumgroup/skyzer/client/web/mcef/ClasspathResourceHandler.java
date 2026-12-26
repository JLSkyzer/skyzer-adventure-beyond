package fr.eriniumgroup.skyzer.client.web.mcef;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import org.cef.callback.CefCallback;
import org.cef.network.CefRequest;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

/** Sert une page ou un fichier de {@code assets/skyzer_beyond/html/} depuis le jar du mod ; 404 sinon. */
final class ClasspathResourceHandler extends BytesResourceHandler {

    private final String resourcePath;

    ClasspathResourceHandler(String resourcePath) {
        this.resourcePath = resourcePath;
    }

    static String mimeOf(String path) {
        int dot = path.lastIndexOf('.');
        String ext = dot < 0 ? "" : path.substring(dot + 1).toLowerCase(Locale.ROOT);
        return switch (ext) {
            case "html" -> "text/html";
            case "js" -> "text/javascript";
            case "css" -> "text/css";
            case "json" -> "application/json";
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            case "svg" -> "image/svg+xml";
            case "ttf" -> "font/ttf";
            case "woff2" -> "font/woff2";
            case "ogg" -> "audio/ogg";
            default -> null;
        };
    }

    @Override
    public boolean processRequest(CefRequest request, CefCallback callback) {
        String mime = mimeOf(resourcePath);
        if (mime == null) {
            set(404, "text/plain", new byte[0], "no-store");
            callback.Continue();
            return true;
        }
        try (InputStream in = SkyzerBeyond.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                set(404, "text/plain", new byte[0], "no-store");
            } else {
                set(200, mime, in.readAllBytes(), "no-cache");
            }
        } catch (IOException e) {
            set(500, "text/plain", new byte[0], "no-store");
        }
        callback.Continue(); // sans cet appel CEF n'obtient jamais la réponse (ERR_UNKNOWN_URL_SCHEME)
        return true;
    }
}
