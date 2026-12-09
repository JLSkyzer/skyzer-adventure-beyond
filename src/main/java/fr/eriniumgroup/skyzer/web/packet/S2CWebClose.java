package fr.eriniumgroup.skyzer.web.packet;

import net.minecraft.network.FriendlyByteBuf;

/** Serveur → client : fermer l'écran web. */
public record S2CWebClose(String screen) {

    public static void encode(S2CWebClose m, FriendlyByteBuf buf) {
        buf.writeUtf(m.screen, 32);
    }

    public static S2CWebClose decode(FriendlyByteBuf buf) {
        return new S2CWebClose(buf.readUtf(32));
    }
}
