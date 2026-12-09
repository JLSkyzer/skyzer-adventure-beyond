package fr.eriniumgroup.skyzer.web.packet;

import fr.eriniumgroup.skyzer.web.WebProtocol;
import net.minecraft.network.FriendlyByteBuf;

/** Page → serveur : une demande d'action pour un écran. */
public record C2SWebAction(String screen, String action, String json) {

    public static void encode(C2SWebAction m, FriendlyByteBuf buf) {
        buf.writeUtf(m.screen, 32);
        buf.writeUtf(m.action, 32);
        buf.writeUtf(m.json, WebProtocol.MAX_ACTION_CHARS);
    }

    public static C2SWebAction decode(FriendlyByteBuf buf) {
        return new C2SWebAction(buf.readUtf(32), buf.readUtf(32), buf.readUtf(WebProtocol.MAX_ACTION_CHARS));
    }
}
