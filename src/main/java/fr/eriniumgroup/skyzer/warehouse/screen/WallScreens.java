package fr.eriniumgroup.skyzer.warehouse.screen;

import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.net.PorterPackets;
import fr.eriniumgroup.skyzer.warehouse.net.S2CWall;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/** Envoie leur contenu aux écrans muraux : une fois par seconde au plus, aux joueurs à moins de 32 blocs, et seulement ce qui change. */
public final class WallScreens {

    private static final double NEAR = 32;
    private static final int EVERY = 20, AGAIN = 400;

    private static final class Sent {
        CompoundTag view = new CompoundTag();
        final Set<UUID> to = new HashSet<>();
    }

    private static final Map<UUID, Sent> SENT = new HashMap<>();

    private WallScreens() {}

    public static void clear() {
        SENT.clear();
    }

    public static void tick(MinecraftServer server, Stream<WarehouseBlockEntity> loaded, long now) {
        if (now % EVERY != 0) {
            return;
        }
        if (now % AGAIN == 0) {
            SENT.clear(); // un client a pu décharger puis recharger l'endroit
        }
        loaded.filter(ScreenBlockEntity.class::isInstance).map(ScreenBlockEntity.class::cast).filter(ScreenBlockEntity::master).toList().forEach(s -> show(server, s));
    }

    static void show(MinecraftServer server, ScreenBlockEntity s) {
        if (!(s.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Vec3 at = Vec3.atCenterOf(s.getBlockPos());
        List<ServerPlayer> near = level.players().stream().filter(p -> p.distanceToSqr(at) < NEAR * NEAR).toList();
        if (near.isEmpty()) {
            SENT.remove(s.storeId());
            return;
        }
        WarehouseService service = WarehouseService.get(server);
        WarehouseNet net = service.net(s);
        CompoundTag view = WallView.of(service, net == null ? WarehouseNet.none() : net, s);
        Sent sent = SENT.computeIfAbsent(s.storeId(), k -> new Sent());
        if (!view.equals(sent.view)) {
            sent.view = view;
            sent.to.clear();
        }
        sent.to.retainAll(near.stream().map(ServerPlayer::getUUID).toList());
        for (ServerPlayer p : near) {
            if (sent.to.add(p.getUUID())) {
                PorterPackets.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new S2CWall(s.getBlockPos(), view));
            }
        }
    }
}
