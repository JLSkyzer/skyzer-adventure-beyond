package fr.eriniumgroup.skyzer.chronicles.team;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/** Qui partage la progression des Chroniques. */
public interface TeamResolver {

    /** Clé de progression du joueur. */
    UUID teamOf(UUID player);

    /** Membres de l'équipe, connectés ou non. */
    Set<UUID> members(UUID teamKey);

    Collection<ServerPlayer> onlineMembers(MinecraftServer server, UUID teamKey);
}
