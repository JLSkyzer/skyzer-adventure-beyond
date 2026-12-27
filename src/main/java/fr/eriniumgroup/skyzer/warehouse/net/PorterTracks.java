package fr.eriniumgroup.skyzer.warehouse.net;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseConfig;
import fr.eriniumgroup.skyzer.warehouse.porter.Porter;
import fr.eriniumgroup.skyzer.warehouse.porter.Pose;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Envoie à chaque joueur les mouvements des robots proches : seulement les nouveaux. */
public final class PorterTracks {

    /** Joueur → robot → numéro du dernier mouvement envoyé. */
    private static final Map<UUID, Map<UUID, Integer>> SENT = new HashMap<>();

    private PorterTracks() {}

    public static void tick(MinecraftServer server, Collection<Porter> porters, long now) {
        double r = WarehouseConfig.trackRadius();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Map<UUID, Integer> known = SENT.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
            Map<UUID, Integer> near = new HashMap<>();
            List<S2CPorters.Track> tracks = new ArrayList<>();
            for (Porter porter : porters) {
                Pose at = porter.motion.last();
                if (!porter.dim.equals(p.level().dimension()) || p.distanceToSqr(at.x(), at.y(), at.z()) > r * r) {
                    continue;
                }
                near.put(porter.id, porter.serial);
                if (!Integer.valueOf(porter.serial).equals(known.get(porter.id))) {
                    tracks.add(track(porter));
                }
            }
            List<UUID> gone = known.keySet().stream().filter(id -> !near.containsKey(id)).toList();
            if (!tracks.isEmpty() || !gone.isEmpty()) {
                PorterPackets.PACKETS.send(p, new S2CPorters(now, tracks, gone));
                known.clear();
                known.putAll(near);
            }
        }
    }

    private static S2CPorters.Track track(Porter p) {
        List<ItemStack> cargo = p.cargo.entrySet().stream().limit(3).map(e -> e.getKey().stack(e.getValue())).toList();
        return new S2CPorters.Track(p.id, p.motion, p.slow, one(p.held), p.target == null || p.target.take() ? ItemStack.EMPTY : one(p.target.key()), cargo);
    }

    private static ItemStack one(@Nullable ItemKey k) {
        return k == null ? ItemStack.EMPTY : k.stack(1);
    }

    public static void forget(UUID player) {
        SENT.remove(player);
    }

    public static void clear() {
        SENT.clear();
    }
}
