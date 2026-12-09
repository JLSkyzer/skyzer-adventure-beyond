package fr.eriniumgroup.skyzer.sceau;

import com.mojang.authlib.GameProfile;
import fr.eriniumgroup.api.RankAPI;
import net.minecraft.server.MinecraftServer;

/** Droits propres au Sceau. */
public final class SceauPerms {

    private SceauPerms() {}

    /** En mode hors ligne l'identifiant du profil n'est pas encore posé pendant la négociation : on calcule celui du mode hors ligne. */
    public static GameProfile withId(GameProfile p) {
        return p.getId() != null ? p : new GameProfile(net.minecraft.core.UUIDUtil.createOfflinePlayerUUID(p.getName()), p.getName());
    }

    public static boolean bypassIpLimit(MinecraftServer server, GameProfile raw) {
        GameProfile profile = withId(raw);
        return RankAPI.hasPermission(profile.getId(), "skyzer_beyond.sceau.bypass_ip_limit", false)
                || server.getPlayerList().isOp(profile);
    }
}
