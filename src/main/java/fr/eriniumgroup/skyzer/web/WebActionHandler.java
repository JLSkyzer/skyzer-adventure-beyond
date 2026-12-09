package fr.eriniumgroup.skyzer.web;

import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;

/** Gestionnaire serveur d'une action de page : une demande, jamais une décision (le serveur valide tout). */
@FunctionalInterface
public interface WebActionHandler {
    void handle(ServerPlayer player, JsonObject payload);
}
