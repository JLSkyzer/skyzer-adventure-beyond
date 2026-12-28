package fr.eriniumgroup.skyzer.domain;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.world.ForgeChunkManager;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Ancrage : garde des chunks chargés tant qu'un membre est là, puis un moment après. Les tickets écrits dans le monde sont
 * jetés à chaque démarrage et reposés d'ici : jamais en double, jamais oubliés après un arrêt brutal.
 */
public final class DomainLoader {

    private record Ticket(ResourceKey<Level> dim, BlockPos owner, long chunk) {}

    private static final Set<Ticket> HELD = new HashSet<>();

    private DomainLoader() {}

    /** À l'initialisation commune, avant tout chargement de monde. */
    static void init() {
        ForgeChunkManager.setForcedChunkLoadingCallback(SkyzerBeyond.MOD_ID, (level, helper) -> {
            List.copyOf(helper.getBlockTickets().keySet()).forEach(helper::removeAllTickets);
            List.copyOf(helper.getEntityTickets().keySet()).forEach(helper::removeAllTickets);
        });
    }

    public static void tick(MinecraftServer server) {
        DomainService s = DomainService.get(server);
        Set<Ticket> wanted = new HashSet<>();
        Map<DomainOwner, Integer> used = new HashMap<>();
        for (Domain d : s.all()) {
            int left = s.loadable(d, used.getOrDefault(d.owner, 0));
            if (d.anchored.isEmpty() || left <= 0 || !s.anyOnline(d.owner) && s.clock() - d.lastSeen > DomainConfig.anchorGraceMillis()) {
                continue;
            }
            for (long c : d.anchored) {
                if (left-- <= 0 || wanted.size() >= DomainConfig.anchorTotal()) {
                    break;
                }
                wanted.add(new Ticket(d.dim, d.beacon, c));
                used.merge(d.owner, 1, Integer::sum);
            }
        }
        List.copyOf(HELD).stream().filter(t -> !wanted.contains(t)).forEach(t -> force(server, t, false));
        wanted.stream().filter(t -> !HELD.contains(t)).forEach(t -> force(server, t, true));
    }

    private static void force(MinecraftServer server, Ticket t, boolean on) {
        ServerLevel level = server.getLevel(t.dim());
        if (level != null) {
            ForgeChunkManager.forceChunk(level, SkyzerBeyond.MOD_ID, t.owner(), ChunkPos.getX(t.chunk()), ChunkPos.getZ(t.chunk()), on, true);
        }
        if (on) {
            HELD.add(t);
        } else {
            HELD.remove(t);
        }
    }

    static void stop(MinecraftServer server) {
        List.copyOf(HELD).forEach(t -> force(server, t, false));
    }

    /** Chunks de ce Domaine vraiment gardés chargés en ce moment. */
    public static int count(Domain d) {
        return (int) HELD.stream().filter(t -> t.dim() == d.dim && t.owner().equals(d.beacon)).count();
    }

    public static int count() {
        return HELD.size();
    }
}
