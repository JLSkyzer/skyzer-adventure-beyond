package fr.eriniumgroup.skyzer.web.packet;

import net.minecraft.network.FriendlyByteBuf;

/** Serveur → client : l'action demandée par cette page n'a pas eu lieu ; {@code why} est la fin d'une clé {@code web.kit.no.*}. */
public record S2CWebRefused(String screen, String why) {

    public static void encode(S2CWebRefused m, FriendlyByteBuf buf) {
        buf.writeUtf(m.screen, 64);
        buf.writeUtf(m.why, 16);
    }

    public static S2CWebRefused decode(FriendlyByteBuf buf) {
        return new S2CWebRefused(buf.readUtf(64), buf.readUtf(16));
    }
}
