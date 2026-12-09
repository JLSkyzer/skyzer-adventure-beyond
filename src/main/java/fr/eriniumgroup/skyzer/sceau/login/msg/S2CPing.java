package fr.eriniumgroup.skyzer.sceau.login.msg;

import net.minecraft.network.FriendlyByteBuf;

/** Maintient la connexion vivante pendant la saisie (le délai de lecture est de 30 s). */
public final class S2CPing extends LoginMsg {

    public final int seq;

    public S2CPing(int seq) {
        this.seq = seq;
    }

    public static void encode(S2CPing m, FriendlyByteBuf b) {
        b.writeVarInt(m.seq);
    }

    public static S2CPing decode(FriendlyByteBuf b) {
        return new S2CPing(b.readVarInt());
    }
}
