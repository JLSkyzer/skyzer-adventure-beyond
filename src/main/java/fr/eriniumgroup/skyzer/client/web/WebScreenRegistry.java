package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Quelle classe d'écran ouvrir pour {@code S2CWebOpen} : celle déclarée par le système, sinon {@link PageWebScreen}. */
public final class WebScreenRegistry {

    private static final Map<String, WebScreenFactory> FACTORIES = new ConcurrentHashMap<>();

    private WebScreenRegistry() {}

    public static void register(String screen, WebScreenFactory factory) {
        if (FACTORIES.putIfAbsent(screen, factory) != null) {
            throw new IllegalStateException("fabrique d'écran déjà enregistrée : " + screen);
        }
    }

    public static Screen create(String screen, JsonObject init, @Nullable BlockPos pos) {
        WebScreenFactory f = FACTORIES.get(screen);
        return f != null ? f.create(screen, init, pos) : new PageWebScreen(screen, init, pos);
    }
}
