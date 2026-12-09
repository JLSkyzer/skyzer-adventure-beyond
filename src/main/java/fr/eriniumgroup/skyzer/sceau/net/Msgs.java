package fr.eriniumgroup.skyzer.sceau.net;

import fr.eriniumgroup.skyzer.sceau.login.msg.LoginMsg;
import net.minecraft.network.FriendlyByteBuf;

/** Messages de la phase de jeu du Sceau (changement de mot de passe). Lectures bornées. */
public final class Msgs {

    private Msgs() {}

    /** Le Sceau s'applique-t-il à ce joueur ? Décide l'affichage du bouton du menu Échap. */
    public record S2CSceauStatus(boolean active) {
        public static void encode(S2CSceauStatus m, FriendlyByteBuf b) {
            b.writeBoolean(m.active);
        }

        public static S2CSceauStatus decode(FriendlyByteBuf b) {
            return new S2CSceauStatus(b.readBoolean());
        }
    }

    /** Défi de changement : preuve de l'ancien mot de passe (salt, iterations, serverNonce), sel du nouveau. */
    public record S2CChangeChallenge(byte[] salt, int iterations, byte[] serverNonce, byte[] newSalt, int newIterations,
                                     int minLength, String messageKey) {
        public static void encode(S2CChangeChallenge m, FriendlyByteBuf b) {
            LoginMsg.writeExact(b, m.salt, 16);
            b.writeVarInt(m.iterations);
            LoginMsg.writeExact(b, m.serverNonce, 32);
            LoginMsg.writeExact(b, m.newSalt, 16);
            b.writeVarInt(m.newIterations);
            b.writeVarInt(m.minLength);
            b.writeUtf(m.messageKey, 64);
        }

        public static S2CChangeChallenge decode(FriendlyByteBuf b) {
            return new S2CChangeChallenge(LoginMsg.readExact(b, 16), b.readVarInt(), LoginMsg.readExact(b, 32),
                    LoginMsg.readExact(b, 16), b.readVarInt(), b.readVarInt(), b.readUtf(64));
        }
    }

    public record C2SChange(byte[] clientNonce, byte[] proofOfCurrent, byte[] newStoredKey, byte[] newServerKey) {
        public static void encode(C2SChange m, FriendlyByteBuf b) {
            LoginMsg.writeExact(b, m.clientNonce, 32);
            LoginMsg.writeExact(b, m.proofOfCurrent, 32);
            LoginMsg.writeExact(b, m.newStoredKey, 32);
            LoginMsg.writeExact(b, m.newServerKey, 32);
        }

        public static C2SChange decode(FriendlyByteBuf b) {
            return new C2SChange(LoginMsg.readExact(b, 32), LoginMsg.readExact(b, 32), LoginMsg.readExact(b, 32), LoginMsg.readExact(b, 32));
        }
    }

    public record S2CChangeResult(boolean ok, String key) {
        public static void encode(S2CChangeResult m, FriendlyByteBuf b) {
            b.writeBoolean(m.ok);
            b.writeUtf(m.key, 64);
        }

        public static S2CChangeResult decode(FriendlyByteBuf b) {
            return new S2CChangeResult(b.readBoolean(), b.readUtf(64));
        }
    }
}
