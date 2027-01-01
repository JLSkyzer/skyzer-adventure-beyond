package fr.eriniumgroup.skyzer.gametest;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.web.WebJsonMergePatch;
import fr.eriniumgroup.skyzer.web.WebParts;
import fr.eriniumgroup.skyzer.web.WebProtocol;
import fr.eriniumgroup.skyzer.web.packet.S2CWebOpen;
import fr.eriniumgroup.skyzer.web.packet.S2CWebPart;
import fr.eriniumgroup.skyzer.web.packet.S2CWebPatch;
import fr.eriniumgroup.skyzer.web.packet.S2CWebState;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;

/** La page d'un joueur de test, reconstruite avec les seuls paquets reçus et les mêmes règles que le client. */
final class WebReplay {

    /** Limite du jeu pour un paquet de mod, du serveur vers le client. */
    private static final int MAX_BYTES = 1_048_576;

    final ServerPlayer player;
    private final WebParts parts = new WebParts();
    JsonObject state = new JsonObject();
    int packets, biggest;

    WebReplay(ServerPlayer player) {
        this.player = player;
    }

    /** Lit tout ce qui est arrivé depuis la dernière fois. */
    WebReplay read() {
        EmbeddedChannel channel = (EmbeddedChannel) player.connection.connection.channel();
        for (Object o; (o = channel.readOutbound()) != null; ) {
            if (o instanceof ClientboundCustomPayloadPacket c && c.getIdentifier().equals(SkyzerBeyond.id("web"))) {
                FriendlyByteBuf buf = c.getData();
                biggest = Math.max(biggest, buf.readableBytes());
                packets++;
                if (biggest > MAX_BYTES) {
                    throw new IllegalStateException("paquet trop gros : " + biggest);
                }
                take(buf.readUnsignedByte(), buf);
            }
        }
        return this;
    }

    /** Numéros dans l'ordre d'enregistrement de {@code WebSetup}. */
    private void take(int kind, FriendlyByteBuf buf) {
        switch (kind) {
            case 1 -> state = json(S2CWebOpen.decode(buf).json());
            case 2 -> {
                JsonObject next = json(S2CWebState.decode(buf).json());
                WebJsonMergePatch.keep(state, next);
                state = next;
            }
            case 3 -> WebJsonMergePatch.into(state, json(S2CWebPatch.decode(buf).json()));
            case 6 -> {
                S2CWebPart part = S2CWebPart.decode(buf);
                parts.add(part.first(), part.text());
            }
            default -> { }
        }
    }

    private JsonObject json(String last) {
        return parts.join(last).flatMap(s -> WebProtocol.parseObject(s, WebProtocol.MAX_JOINED_CHARS))
                .orElseThrow(() -> new IllegalStateException("état illisible"));
    }
}
