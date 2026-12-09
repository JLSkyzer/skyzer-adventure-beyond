package fr.eriniumgroup.skyzer.sceau.login.msg;

import net.minecraft.network.FriendlyByteBuf;

public final class C2SLoginProof extends LoginMsg {

    public final byte[] clientNonce;
    public final byte[] proof;

    public C2SLoginProof(byte[] clientNonce, byte[] proof) {
        this.clientNonce = clientNonce;
        this.proof = proof;
    }

    public static void encode(C2SLoginProof m, FriendlyByteBuf b) {
        writeExact(b, m.clientNonce, 32);
        writeExact(b, m.proof, 32);
    }

    public static C2SLoginProof decode(FriendlyByteBuf b) {
        return new C2SLoginProof(readExact(b, 32), readExact(b, 32));
    }
}
