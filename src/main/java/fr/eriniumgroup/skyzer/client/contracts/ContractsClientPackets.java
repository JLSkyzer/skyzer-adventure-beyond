package fr.eriniumgroup.skyzer.client.contracts;

import fr.eriniumgroup.skyzer.client.toast.SkyzerToast;
import fr.eriniumgroup.skyzer.contracts.network.ContractToastPacket;
import net.minecraft.network.chat.Component;

/** Réception, côté client, des paquets des Contrats. */
public final class ContractsClientPackets {

    private ContractsClientPackets() {}

    public static void toast(ContractToastPacket m) {
        Component label = Component.Serializer.fromJson(m.labelJson());
        SkyzerToast.show(SkyzerToast.Kind.CONTRACT, Component.translatable("skyzer_beyond.contracts.toast.complete"),
                label == null ? Component.empty() : label, m.icon());
    }
}
