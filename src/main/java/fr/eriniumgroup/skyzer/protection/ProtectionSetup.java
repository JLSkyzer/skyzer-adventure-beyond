package fr.eriniumgroup.skyzer.protection;

import fr.eriniumgroup.skyzer.core.network.PacketRegistrar;
import fr.eriniumgroup.skyzer.core.network.SkyzerNetwork;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.simple.SimpleChannel;

/** Branchement des blocs protégés : canal « protection » et paquet de démontage. */
public final class ProtectionSetup {

    public static final SimpleChannel CHANNEL = SkyzerNetwork.channel("protection", "1");
    public static final PacketRegistrar PACKETS = new PacketRegistrar(CHANNEL);

    private ProtectionSetup() {}

    public static void init(IEventBus modBus) {
        PACKETS.toServer(DismantlePacket.class, DismantlePacket::encode, DismantlePacket::decode, DismantlePacket::handle);
        ProtectionContent.register();
    }
}
