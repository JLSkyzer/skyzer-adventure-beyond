package fr.eriniumgroup.skyzer.warehouse.net;

import fr.eriniumgroup.skyzer.core.network.PacketRegistrar;
import fr.eriniumgroup.skyzer.core.network.SkyzerNetwork;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Consumer;

/** Canal « warehouse » : mouvements des robots, envoyés aux joueurs proches. */
public final class PorterPackets {

    public static final SimpleChannel CHANNEL = SkyzerNetwork.channel("warehouse", "1");
    public static final PacketRegistrar PACKETS = new PacketRegistrar(CHANNEL);

    private static volatile Consumer<S2CPorters> clientSink = m -> {};

    private PorterPackets() {}

    public static void init() {
        PACKETS.toClient(S2CPorters.class, S2CPorters::encode, S2CPorters::decode, m -> clientSink.accept(m));
    }

    public static void setClientSink(Consumer<S2CPorters> sink) {
        clientSink = sink;
    }
}
