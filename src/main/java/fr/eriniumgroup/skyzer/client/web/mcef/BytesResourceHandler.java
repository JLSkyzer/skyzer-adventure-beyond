package fr.eriniumgroup.skyzer.client.web.mcef;

import org.cef.callback.CefCallback;
import org.cef.handler.CefResourceHandler;
import org.cef.misc.IntRef;
import org.cef.misc.StringRef;
import org.cef.network.CefRequest;
import org.cef.network.CefResponse;

/** Réponse faite d'octets déjà prêts (ou prêts après {@link #prepare}), avec type, statut et cache. */
abstract class BytesResourceHandler implements CefResourceHandler {

    private byte[] data = new byte[0];
    private int status = 404;
    private String mime = "text/plain";
    private String cache = "no-store";
    private int offset;

    protected final void set(int status, String mime, byte[] data, String cacheControl) {
        this.status = status;
        this.mime = mime;
        this.data = data;
        this.cache = cacheControl;
    }

    @Override
    public abstract boolean processRequest(CefRequest request, CefCallback callback);

    @Override
    public void getResponseHeaders(CefResponse response, IntRef length, StringRef redirect) {
        response.setStatus(status);
        response.setMimeType(mime);
        response.setHeaderByName("Cache-Control", cache, true);
        length.set(data.length);
    }

    @Override
    public boolean readResponse(byte[] out, int toRead, IntRef read, CefCallback callback) {
        int n = Math.min(toRead, data.length - offset);
        if (n <= 0) {
            read.set(0);
            return false;
        }
        System.arraycopy(data, offset, out, 0, n);
        offset += n;
        read.set(n);
        return true;
    }

    @Override
    public void cancel() {}
}
