package fr.eriniumgroup.skyzer.sceau.login;

import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.login.ClientboundCustomQueryPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.LoginWrapper;

import java.util.concurrent.atomic.AtomicInteger;

/** Envoi d'un message serveur → client pendant la connexion, enveloppé comme le fait Forge. */
public final class LoginWire {

    private static final AtomicInteger COUNTER = new AtomicInteger();

    private LoginWire() {}

    /** Enveloppe : canal, longueur, octets (sinon la réponse du client serait routée vers fml:loginwrapper). */
    public static FriendlyByteBuf wrap(ResourceLocation channel, byte[] payload) {
        FriendlyByteBuf env = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        env.writeResourceLocation(channel);
        env.writeVarInt(payload.length);
        env.writeBytes(payload);
        return env;
    }

    public static void send(Connection c, Object msg) {
        FriendlyByteBuf inner = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        SceauLoginNet.channel().encodeMessage(msg, inner);
        byte[] bytes = new byte[inner.readableBytes()];
        inner.readBytes(bytes);
        int txId = 0x5CE0_0000 + COUNTER.getAndIncrement();
        c.send(new ClientboundCustomQueryPacket(txId, LoginWrapper.WRAPPER, wrap(SceauLoginNet.CHANNEL, bytes)));
    }
}
