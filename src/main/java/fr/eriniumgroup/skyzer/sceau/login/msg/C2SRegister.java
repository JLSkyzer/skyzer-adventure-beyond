package fr.eriniumgroup.skyzer.sceau.login.msg;

import net.minecraft.network.FriendlyByteBuf;

/** Le vérifieur (StoredKey, ServerKey) circule une fois, à l'inscription, sur une connexion non chiffrée (§4.4, accepté). */
public final class C2SRegister extends LoginMsg {

    public final byte[] storedKey;
    public final byte[] serverKey;

    public C2SRegister(byte[] storedKey, byte[] serverKey) {
        this.storedKey = storedKey;
        this.serverKey = serverKey;
    }

    public static void encode(C2SRegister m, FriendlyByteBuf b) {
        writeExact(b, m.storedKey, 32);
        writeExact(b, m.serverKey, 32);
    }

    public static C2SRegister decode(FriendlyByteBuf b) {
        return new C2SRegister(readExact(b, 32), readExact(b, 32));
    }
}
