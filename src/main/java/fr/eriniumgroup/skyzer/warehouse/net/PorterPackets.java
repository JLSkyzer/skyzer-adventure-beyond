package fr.eriniumgroup.skyzer.warehouse.net;

import fr.eriniumgroup.skyzer.core.network.PacketRegistrar;
import fr.eriniumgroup.skyzer.core.network.SkyzerNetwork;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Consumer;

/** Canal « warehouse » : mouvements des robots pour les joueurs proches, alertes pour celui qui a demandé. */
public final class PorterPackets {

    public static final SimpleChannel CHANNEL = SkyzerNetwork.channel("warehouse", "6");
    public static final PacketRegistrar PACKETS = new PacketRegistrar(CHANNEL);

    private static volatile Consumer<S2CPorters> clientSink = m -> {};
    private static volatile Consumer<S2CAlert> alertSink = m -> {};

    private static volatile Consumer<S2CGlow> glowSink = m -> {};

    private static volatile Consumer<S2CWall> wallSink = m -> {};

    private PorterPackets() {}

    public static void init() {
        PACKETS.toClient(S2CPorters.class, S2CPorters::encode, S2CPorters::decode, m -> clientSink.accept(m));
        PACKETS.toClient(S2CAlert.class, S2CAlert::encode, S2CAlert::decode, m -> alertSink.accept(m));
        PACKETS.toServer(fr.eriniumgroup.skyzer.warehouse.craft.C2SFillCard.class, fr.eriniumgroup.skyzer.warehouse.craft.C2SFillCard::encode, fr.eriniumgroup.skyzer.warehouse.craft.C2SFillCard::decode,
                (m, p) -> fr.eriniumgroup.skyzer.warehouse.craft.CraftHandlers.fill(p, m));
        PACKETS.toClient(S2CGlow.class, S2CGlow::encode, S2CGlow::decode, m -> glowSink.accept(m));
        PACKETS.toServer(C2SRide.class, C2SRide::encode, C2SRide::decode, (m, p) -> fr.eriniumgroup.skyzer.warehouse.WarehouseService.get(p.server).ride(p, m.porter()));
        PACKETS.toClient(S2CWall.class, S2CWall::encode, S2CWall::decode, m -> wallSink.accept(m));
    }

    public static void setWallSink(Consumer<S2CWall> sink) {
        wallSink = sink;
    }

    public static void setGlowSink(Consumer<S2CGlow> sink) {
        glowSink = sink;
    }

    public static void setClientSink(Consumer<S2CPorters> sink) {
        clientSink = sink;
    }

    public static void setAlertSink(Consumer<S2CAlert> sink) {
        alertSink = sink;
    }
}
