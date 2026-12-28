package fr.eriniumgroup.skyzer.sceau.login.msg;

import fr.eriniumgroup.skyzer.sceau.crypto.ResetCode;
import net.minecraft.network.FriendlyByteBuf;

/** Le vérifieur (StoredKey, ServerKey) circule une fois, à l'inscription, sur une connexion non chiffrée (§4.4, accepté). */
public final class C2SRegister extends LoginMsg {

    public final byte[] storedKey;
    public final byte[] serverKey;
    /** Code donné par le staff après une remise à zéro ; vide sinon. */
    public final String code;

    public C2SRegister(byte[] storedKey, byte[] serverKey, String code) {
        this.storedKey = storedKey;
        this.serverKey = serverKey;
        this.code = code;
    }

    public static void encode(C2SRegister m, FriendlyByteBuf b) {
        writeExact(b, m.storedKey, 32);
        writeExact(b, m.serverKey, 32);
        b.writeUtf(m.code, ResetCode.MAX_TYPED);
    }

    public static C2SRegister decode(FriendlyByteBuf b) {
        return new C2SRegister(readExact(b, 32), readExact(b, 32), b.readUtf(ResetCode.MAX_TYPED));
    }
}
