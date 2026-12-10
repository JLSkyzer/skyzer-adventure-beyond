package fr.eriniumgroup.skyzer.contracts.profile;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.web.WebJson;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

import java.util.UUID;

/** Ce qu'il faut à une page pour dessiner la tête d'un joueur avec son cadre (kit/avatar.js). */
public final class AvatarJson {

    private AvatarJson() {}

    public static JsonObject of(MinecraftServer server, UUID player) {
        JsonObject o = new JsonObject();
        o.addProperty("uuid", player.toString().replace("-", ""));
        // kit/avatar.js attend le nom court : « seve », pas « frame-seve »
        o.addProperty("frame", CosmeticService.get(server).frameOf(player)
                .map(css -> css.startsWith("frame-") ? css.substring("frame-".length()) : css).orElse("none"));
        o.add("name", WebJson.text(Component.literal(String.valueOf(EconomyService.get(server).nameOf(player)))));
        return o;
    }
}
