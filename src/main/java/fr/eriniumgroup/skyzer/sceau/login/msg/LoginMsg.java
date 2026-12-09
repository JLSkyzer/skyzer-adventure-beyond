package fr.eriniumgroup.skyzer.sceau.login.msg;

import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;

import java.util.function.IntSupplier;

/** Message de la phase de connexion : porte l'indice de requête posé par Forge ({@code loginIndex}). Lectures bornées. */
public abstract class LoginMsg implements IntSupplier {

    private int loginIndex;

    public void setLoginIndex(int i) {
        this.loginIndex = i;
    }

    @Override
    public int getAsInt() {
        return loginIndex;
    }

    public static byte[] readExact(FriendlyByteBuf b, int n) {
        if (b.readableBytes() < n) {
            throw new DecoderException("tableau trop court");
        }
        byte[] out = new byte[n];
        b.readBytes(out);
        return out;
    }

    public static void writeExact(FriendlyByteBuf b, byte[] a, int n) {
        if (a.length != n) {
            throw new IllegalArgumentException("taille " + a.length + " au lieu de " + n);
        }
        b.writeBytes(a);
    }
}
