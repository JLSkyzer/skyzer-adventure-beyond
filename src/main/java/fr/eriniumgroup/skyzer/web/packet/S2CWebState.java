package fr.eriniumgroup.skyzer.web.packet;

import fr.eriniumgroup.skyzer.web.WebProtocol;
import net.minecraft.network.FriendlyByteBuf;

/** Serveur → client : état complet d'un écran déjà ouvert. */
public record S2CWebState(String screen, String json) {

    public static void encode(S2CWebState m, FriendlyByteBuf buf) {
        buf.writeUtf(m.screen, 32);
        buf.writeUtf(m.json, WebProtocol.MAX_STATE_CHARS);
    }

    public static S2CWebState decode(FriendlyByteBuf buf) {
        return new S2CWebState(buf.readUtf(32), buf.readUtf(WebProtocol.MAX_STATE_CHARS));
    }
}
