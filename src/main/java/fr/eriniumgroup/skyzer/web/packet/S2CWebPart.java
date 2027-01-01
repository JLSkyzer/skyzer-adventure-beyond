package fr.eriniumgroup.skyzer.web.packet;

import fr.eriniumgroup.skyzer.web.WebProtocol;
import net.minecraft.network.FriendlyByteBuf;

/** Serveur → client : début d'un état trop gros pour un paquet ; la fin arrive dans le paquet d'état qui suit. */
public record S2CWebPart(boolean first, String text) {

    public static void encode(S2CWebPart m, FriendlyByteBuf buf) {
        buf.writeBoolean(m.first);
        buf.writeUtf(m.text, WebProtocol.MAX_STATE_CHARS);
    }

    public static S2CWebPart decode(FriendlyByteBuf buf) {
        return new S2CWebPart(buf.readBoolean(), buf.readUtf(WebProtocol.MAX_STATE_CHARS));
    }
}
