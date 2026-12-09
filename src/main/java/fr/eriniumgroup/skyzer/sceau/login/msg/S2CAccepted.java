package fr.eriniumgroup.skyzer.sceau.login.msg;

import net.minecraft.network.FriendlyByteBuf;

/** Entrée acceptée ; signature du serveur (preuve réciproque) vide à l'inscription. */
public final class S2CAccepted extends LoginMsg {

    public final byte[] serverSignature;

    public S2CAccepted(byte[] serverSignature) {
        this.serverSignature = serverSignature;
    }

    public static void encode(S2CAccepted m, FriendlyByteBuf b) {
        b.writeByteArray(m.serverSignature);
    }

    public static S2CAccepted decode(FriendlyByteBuf b) {
        byte[] a = b.readByteArray(32);
        if (a.length != 0 && a.length != 32) {
            throw new io.netty.handler.codec.DecoderException("signature de taille inattendue");
        }
        return new S2CAccepted(a);
    }
}
