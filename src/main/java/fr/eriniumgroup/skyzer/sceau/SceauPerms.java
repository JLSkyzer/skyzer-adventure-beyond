package fr.eriniumgroup.skyzer.sceau;

import com.mojang.authlib.GameProfile;
import fr.eriniumgroup.api.RankAPI;
import net.minecraft.server.MinecraftServer;

/** Droits propres au Sceau. */
public final class SceauPerms {

    private SceauPerms() {}

    public static boolean bypassIpLimit(MinecraftServer server, GameProfile profile) {
        return RankAPI.hasPermission(profile.getId(), "skyzer_beyond.sceau.bypass_ip_limit", false)
                || server.getPlayerList().isOp(profile);
    }
}
