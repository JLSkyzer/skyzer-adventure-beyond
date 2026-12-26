package fr.eriniumgroup.skyzer.crew;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/** Questions posées par les mods du pack (SecurityCraft, Xaero) : jamais d'exception pour une réponse absente. */
public final class CrewBridge {

    private CrewBridge() {}

    @Nullable
    private static UUID parse(@Nullable String id) {
        try {
            return id == null ? null : UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            // « ownerUUID » : bloc sans propriétaire
            return null;
        }
    }

    public static boolean sameCrew(@Nullable String a, @Nullable String b) {
        UUID x = parse(a), y = parse(b);
        return x != null && y != null && CrewIndex.sameCrew(x, y);
    }

    /** Membres en ligne de l'Équipage du propriétaire ; vide sans Équipage. */
    public static List<ServerPlayer> online(@Nullable MinecraftServer server, @Nullable String owner) {
        UUID id = parse(owner);
        if (server == null || id == null || !CrewConfig.enabled()) {
            return List.of();
        }
        CrewService crews = CrewService.get(server);
        return crews.of(id).map(crews::online).orElse(List.of());
    }

    /** Vrai si {@code followed} montre sa position à {@code follower} : même Équipage, partage laissé ouvert. */
    public static boolean showsPosition(Player follower, Player followed) {
        return followed instanceof ServerPlayer p && CrewConfig.enabled() && CrewIndex.sameCrew(follower.getUUID(), p.getUUID())
                && CrewService.get(p.server).of(p.getUUID()).flatMap(c -> c.member(p.getUUID())).filter(CrewMember::shareLocation).isPresent();
    }
}
