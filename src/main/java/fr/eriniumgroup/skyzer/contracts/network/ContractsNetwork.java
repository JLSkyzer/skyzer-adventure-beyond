package fr.eriniumgroup.skyzer.contracts.network;

import fr.eriniumgroup.skyzer.contracts.ContractService;
import fr.eriniumgroup.skyzer.contracts.ContractTargets;
import fr.eriniumgroup.skyzer.core.network.PacketRegistrar;
import fr.eriniumgroup.skyzer.core.network.SkyzerNetwork;
import net.minecraft.network.chat.Component;

/** Canal « contracts ». */
public final class ContractsNetwork {

    private ContractsNetwork() {}

    public static void init() {
        PacketRegistrar packets = new PacketRegistrar(SkyzerNetwork.channel("contracts", "1"));
        packets.toClient(ContractToastPacket.class, ContractToastPacket::encode, ContractToastPacket::decode,
                m -> fr.eriniumgroup.skyzer.client.contracts.ContractsClientPackets.toast(m));
        ContractService.addCompletionListener((p, c) -> packets.send(p, new ContractToastPacket(
                Component.Serializer.toJson(ContractTargets.label(c)), ContractTargets.icon(c))));
    }
}
