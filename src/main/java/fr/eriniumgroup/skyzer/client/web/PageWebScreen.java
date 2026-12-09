package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

/** Écran web par défaut : une page, l'état du serveur, rien de plus. */
public final class PageWebScreen extends WebScreen {

    public PageWebScreen(String screen, JsonObject init, @Nullable BlockPos pos) {
        super(screen, init, pos);
    }

    /**
     * Les pages pures se dessinent dans un espace de conception d'au moins 960 x 540 pixels CSS, quelle que soit l'échelle
     * d'interface de Minecraft (à l'échelle 3 en 720p, la fenêtre CSS ne ferait que 427 x 240 et tout déborderait).
     */
    @Override
    protected double pageScale() {
        return Math.max(1.0, minecraft.getWindow().getHeight() / 540.0) * fr.eriniumgroup.skyzer.web.WebClientConfig.SCALE.get();
    }
}
