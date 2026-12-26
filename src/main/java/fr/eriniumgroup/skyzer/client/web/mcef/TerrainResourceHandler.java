package fr.eriniumgroup.skyzer.client.web.mcef;

import fr.eriniumgroup.skyzer.client.domain.TerrainImage;
import fr.eriniumgroup.skyzer.client.web.WebPages;
import net.minecraft.client.Minecraft;
import org.cef.callback.CefCallback;
import org.cef.network.CefRequest;

/** Terrain vu de dessus, dessiné sur le fil de rendu à partir des chunks déjà chargés par le client. */
final class TerrainResourceHandler extends BytesResourceHandler {

    private final WebPages.Terrain terrain;

    TerrainResourceHandler(WebPages.Terrain terrain) {
        this.terrain = terrain;
    }

    @Override
    public boolean processRequest(CefRequest request, CefCallback callback) {
        Minecraft.getInstance().tell(() -> {
            set(200, "image/png", TerrainImage.png(terrain.x(), terrain.z(), terrain.size()), "no-store");
            callback.Continue();
        });
        return true;
    }
}
