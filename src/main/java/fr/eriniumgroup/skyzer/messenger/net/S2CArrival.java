package fr.eriniumgroup.skyzer.messenger.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

/** Un Messager est arrivé : titre et détail (composants JSON), icône. */
public record S2CArrival(String title, String text, ItemStack icon) {

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(title, 16_000);
        buf.writeUtf(text, 16_000);
        buf.writeItem(icon);
    }

    public static S2CArrival decode(FriendlyByteBuf buf) {
        return new S2CArrival(buf.readUtf(16_000), buf.readUtf(16_000), buf.readItem());
    }
}
