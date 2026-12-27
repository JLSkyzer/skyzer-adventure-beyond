package fr.eriniumgroup.skyzer.warehouse.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Alerte pour celui qui a demandé, où qu'il soit : le client décide seul du son et du message, selon ses réglages. */
public record S2CAlert(boolean ready, Component title, Component text, ItemStack icon) {

    public static void encode(S2CAlert m, FriendlyByteBuf buf) {
        buf.writeBoolean(m.ready);
        buf.writeComponent(m.title);
        buf.writeComponent(m.text);
        buf.writeItem(m.icon);
    }

    public static S2CAlert decode(FriendlyByteBuf buf) {
        return new S2CAlert(buf.readBoolean(), buf.readComponent(), buf.readComponent(), buf.readItem());
    }
}
