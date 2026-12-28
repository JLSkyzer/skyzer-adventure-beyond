package fr.eriniumgroup.skyzer.sceau.login.msg;

import net.minecraft.network.FriendlyByteBuf;

/** Défi du serveur : inscription, connexion, ou réinscription avec un code du staff. {@code messageKey} vide si aucun message. */
public final class S2CChallenge extends LoginMsg {

    public static final byte REGISTER = 0, LOGIN = 1, RESET = 2;

    public final byte mode;
    public final String name;
    public final byte[] salt;
    public final int iterations;
    public final byte[] serverNonce;
    public final int attemptsLeft;
    public final int remainingSeconds;
    public final int minLength;
    public final String messageKey;

    public S2CChallenge(byte mode, String name, byte[] salt, int iterations, byte[] serverNonce, int attemptsLeft,
                        int remainingSeconds, int minLength, String messageKey) {
        this.mode = mode;
        this.name = name;
        this.salt = salt;
        this.iterations = iterations;
        this.serverNonce = serverNonce;
        this.attemptsLeft = attemptsLeft;
        this.remainingSeconds = remainingSeconds;
        this.minLength = minLength;
        this.messageKey = messageKey;
    }

    public static void encode(S2CChallenge m, FriendlyByteBuf b) {
        b.writeByte(m.mode);
        b.writeUtf(m.name, 64);
        writeExact(b, m.salt, 16);
        b.writeVarInt(m.iterations);
        writeExact(b, m.serverNonce, 32);
        b.writeVarInt(m.attemptsLeft);
        b.writeVarInt(m.remainingSeconds);
        b.writeVarInt(m.minLength);
        b.writeUtf(m.messageKey, 64);
    }

    public static S2CChallenge decode(FriendlyByteBuf b) {
        return new S2CChallenge(b.readByte(), b.readUtf(64), readExact(b, 16), b.readVarInt(), readExact(b, 32),
                b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readUtf(64));
    }
}
