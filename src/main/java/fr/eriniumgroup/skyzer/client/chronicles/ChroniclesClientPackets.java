package fr.eriniumgroup.skyzer.client.chronicles;

import fr.eriniumgroup.skyzer.chronicles.network.QuestToastPacket;
import fr.eriniumgroup.skyzer.client.toast.SkyzerToast;
import net.minecraft.network.chat.Component;

/** Réception, côté client, des paquets des Chroniques. */
public final class ChroniclesClientPackets {

    private ChroniclesClientPackets() {}

    public static void toast(QuestToastPacket m) {
        Component title = Component.Serializer.fromJson(m.titleJson());
        SkyzerToast.show(SkyzerToast.Kind.QUEST, Component.translatable("skyzer_beyond.chronicles.toast.complete"),
                title == null ? Component.literal(m.questId()) : title, m.icon());
    }
}
