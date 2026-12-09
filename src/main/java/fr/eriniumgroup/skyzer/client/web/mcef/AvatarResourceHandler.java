package fr.eriniumgroup.skyzer.client.web.mcef;

import fr.eriniumgroup.skyzer.client.web.WebAvatars;
import fr.eriniumgroup.skyzer.client.web.WebPages;
import net.minecraft.client.Minecraft;
import org.cef.callback.CefCallback;
import org.cef.network.CefRequest;

/** Tête de joueur (F12) : fournie par {@link WebAvatars}, sur le fil de rendu. */
final class AvatarResourceHandler extends BytesResourceHandler {

    private final WebPages.Avatar avatar;

    AvatarResourceHandler(WebPages.Avatar avatar) {
        this.avatar = avatar;
    }

    @Override
    public boolean processRequest(CefRequest request, CefCallback callback) {
        Minecraft.getInstance().tell(() -> {
            set(200, "image/png", WebAvatars.png(avatar.uuid()), "max-age=300");
            callback.Continue();
        });
        return true;
    }
}
