package fr.eriniumgroup.skyzer.web.packet;

import fr.eriniumgroup.skyzer.web.WebProtocol;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

import javax.annotation.Nullable;

/** Serveur → client : ouvrir un écran web avec son état complet. */
public record S2CWebOpen(String screen, String json, @Nullable BlockPos pos) {

    public static void encode(S2CWebOpen m, FriendlyByteBuf buf) {
        buf.writeUtf(m.screen, 32);
        buf.writeUtf(m.json, WebProtocol.MAX_STATE_CHARS);
        buf.writeBoolean(m.pos != null);
        if (m.pos != null) {
            buf.writeBlockPos(m.pos);
        }
    }

    public static S2CWebOpen decode(FriendlyByteBuf buf) {
        String screen = buf.readUtf(32);
        String json = buf.readUtf(WebProtocol.MAX_STATE_CHARS);
        BlockPos pos = buf.readBoolean() ? buf.readBlockPos() : null;
        return new S2CWebOpen(screen, json, pos);
    }
}
