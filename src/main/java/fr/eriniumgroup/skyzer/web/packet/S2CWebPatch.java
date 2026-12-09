package fr.eriniumgroup.skyzer.web.packet;

import fr.eriniumgroup.skyzer.web.WebProtocol;
import net.minecraft.network.FriendlyByteBuf;

/** Serveur → client : différence (JSON Merge Patch) d'un écran déjà ouvert. */
public record S2CWebPatch(String screen, String json) {

    public static void encode(S2CWebPatch m, FriendlyByteBuf buf) {
        buf.writeUtf(m.screen, 32);
        buf.writeUtf(m.json, WebProtocol.MAX_STATE_CHARS);
    }

    public static S2CWebPatch decode(FriendlyByteBuf buf) {
        return new S2CWebPatch(buf.readUtf(32), buf.readUtf(WebProtocol.MAX_STATE_CHARS));
    }
}
