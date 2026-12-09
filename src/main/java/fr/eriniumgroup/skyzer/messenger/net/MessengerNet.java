package fr.eriniumgroup.skyzer.messenger.net;

import fr.eriniumgroup.skyzer.core.network.PacketRegistrar;
import fr.eriniumgroup.skyzer.core.network.SkyzerNetwork;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Consumer;

/** Canal « messenger » : trajectoires des Messagers envoyées aux joueurs proches. */
public final class MessengerNet {

    public static final SimpleChannel CHANNEL = SkyzerNetwork.channel("messenger", "1");
    public static final PacketRegistrar PACKETS = new PacketRegistrar(CHANNEL);

    private static volatile Consumer<S2CFlightTracks> clientSink = m -> {};

    private MessengerNet() {}

    public static void init() {
        PACKETS.toClient(S2CFlightTracks.class, S2CFlightTracks::encode, S2CFlightTracks::decode, m -> clientSink.accept(m));
    }

    /** Posé par le code client ; sur un serveur, les paquets reçus sont ignorés. */
    public static void setClientSink(Consumer<S2CFlightTracks> sink) {
        clientSink = sink;
    }
}
