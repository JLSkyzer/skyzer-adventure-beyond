package fr.eriniumgroup.skyzer.warehouse.net;

import fr.eriniumgroup.skyzer.crew.CrewService;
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
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

/** Envoie à chaque joueur les mouvements des robots proches : seulement les nouveaux. */
public final class PorterTracks {

    /** Joueur → robot → numéro du dernier mouvement envoyé, mêlé à sa livrée : un nouveau blason se voit aussitôt. */
    private static final Map<UUID, Map<UUID, Integer>> SENT = new HashMap<>();

    private PorterTracks() {}

    /** @param owner propriétaire du Garage d'un robot */
    public static void tick(MinecraftServer server, Collection<Porter> porters, Function<UUID, UUID> owner, long now) {
        Map<UUID, S2CPorters.Livery> liveries = new HashMap<>();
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
                if (!liveries.containsKey(porter.id)) {
                    liveries.put(porter.id, livery(server, owner.apply(porter.id)));
                }
                S2CPorters.Livery livery = liveries.get(porter.id);
                int state = porter.serial * 31 + Objects.hashCode(livery);
                near.put(porter.id, state);
                if (!Integer.valueOf(state).equals(known.get(porter.id))) {
                    tracks.add(track(porter, livery));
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

    @Nullable
    public static S2CPorters.Livery livery(MinecraftServer server, @Nullable UUID owner) {
        return owner == null ? null : CrewService.get(server).of(owner).map(c -> new S2CPorters.Livery(c.tag(), c.crest())).orElse(null);
    }

    private static S2CPorters.Track track(Porter p, @Nullable S2CPorters.Livery livery) {
        List<ItemStack> cargo = p.cargo.entrySet().stream().limit(3).map(e -> e.getKey().stack(e.getValue())).toList();
        return new S2CPorters.Track(p.id, p.motion, p.slow, one(p.held), p.target == null || p.target.take() ? ItemStack.EMPTY : one(p.target.key()), cargo, livery);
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
