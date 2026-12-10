package fr.eriniumgroup.skyzer.chronicles.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

/** Toast de fin de quête : titre (composant JSON) et icône. */
public record QuestToastPacket(String questId, String titleJson, ItemStack icon, byte kind) {

    public static final byte KIND_QUEST = 0;

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(questId, 64);
        buf.writeUtf(titleJson, 16_000);
        buf.writeItem(icon);
        buf.writeByte(kind);
    }

    public static QuestToastPacket decode(FriendlyByteBuf buf) {
        return new QuestToastPacket(buf.readUtf(64), buf.readUtf(16_000), buf.readItem(), buf.readByte());
    }
}
