package fr.eriniumgroup.skyzer.essentials.player;

import net.minecraft.core.GlobalPos;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Fiche d'un joueur connu du serveur. */
public record PlayerRecord(UUID id, String name, long firstJoin, long lastSeen, String lastIp, long playTicksAtLogout,
                           @Nullable GlobalPos backPos, float backYaw, float backPitch) {

    public PlayerRecord withBack(@Nullable GlobalPos pos, float yaw, float pitch) {
        return new PlayerRecord(id, name, firstJoin, lastSeen, lastIp, playTicksAtLogout, pos, yaw, pitch);
    }
}
