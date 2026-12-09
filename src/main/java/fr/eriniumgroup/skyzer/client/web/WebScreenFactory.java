package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.screens.Screen;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;

/** Fabrique de l'écran client d'un écran web (par défaut {@link PageWebScreen}). */
@FunctionalInterface
public interface WebScreenFactory {
    Screen create(String screen, JsonObject init, @Nullable BlockPos pos);
}
