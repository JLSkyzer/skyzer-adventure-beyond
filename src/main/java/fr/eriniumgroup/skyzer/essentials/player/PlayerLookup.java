package fr.eriniumgroup.skyzer.essentials.player;

import com.mojang.authlib.GameProfile;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/** Résolution d'un pseudo : joueur en ligne, sinon fiche connue. Jamais de profil inventé. */
public final class PlayerLookup {

    private PlayerLookup() {}

    public static Optional<GameProfile> resolve(MinecraftServer server, String name) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.getGameProfile().getName().equalsIgnoreCase(name)) {
                return Optional.of(p.getGameProfile());
            }
        }
        return PlayerRecords.get(server).byName(name).map(r -> new GameProfile(r.id(), r.name()));
    }
}
