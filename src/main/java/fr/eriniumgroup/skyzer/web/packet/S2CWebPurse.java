package fr.eriniumgroup.skyzer.web.packet;

import net.minecraft.network.FriendlyByteBuf;

/** Serveur → client : la bourse du joueur, montrée au même endroit par toutes les pages. */
public record S2CWebPurse(String text) {

    public static void encode(S2CWebPurse m, FriendlyByteBuf buf) {
        buf.writeUtf(m.text, 48);
    }

    public static S2CWebPurse decode(FriendlyByteBuf buf) {
        return new S2CWebPurse(buf.readUtf(48));
    }
}
