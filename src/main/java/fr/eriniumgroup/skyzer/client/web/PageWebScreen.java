package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

/** Écran web par défaut : une page, l'état du serveur, rien de plus. */
public final class PageWebScreen extends WebScreen {

    public PageWebScreen(String screen, JsonObject init, @Nullable BlockPos pos) {
        super(screen, init, pos);
    }
}
