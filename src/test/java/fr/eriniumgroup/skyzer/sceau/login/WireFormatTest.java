package fr.eriniumgroup.skyzer.sceau.login;

import fr.eriniumgroup.skyzer.sceau.crypto.Credentials;
import fr.eriniumgroup.skyzer.sceau.crypto.ScramClient;
import fr.eriniumgroup.skyzer.sceau.login.msg.C2SLoginProof;
import fr.eriniumgroup.skyzer.sceau.login.msg.C2SRegister;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WireFormatTest {

    private static boolean contains(byte[] hay, byte[] needle) {
        outer:
        for (int i = 0; i + needle.length <= hay.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (hay[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }

    @Test
    void enveloppeCommeForge() {
        ResourceLocation ch = new ResourceLocation("skyzer_beyond", "sceau_login");
        FriendlyByteBuf env = LoginWire.wrap(ch, new byte[]{1, 2, 3});
        assertEquals(ch, env.readResourceLocation());
        assertEquals(3, env.readVarInt());
    }

    @Test
    void leMotDePasseNeSortJamaisEnClair() {
        String mdp = "Tr3sS3cret!éà";
        byte[] salt = new byte[16], sn = new byte[32], cn = new byte[32];
        FriendlyByteBuf a = new FriendlyByteBuf(Unpooled.buffer());
        C2SLoginProof.encode(new C2SLoginProof(cn, ScramClient.prove(mdp, "Steve", salt, 210_000, sn, cn).clientProof()), a);
        Credentials c = ScramClient.register(mdp, salt, 210_000);
        FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.buffer());
        C2SRegister.encode(new C2SRegister(c.storedKey(), c.serverKey(), ""), b);
        for (FriendlyByteBuf buf : List.of(a, b)) {
            byte[] all = new byte[buf.readableBytes()];
            buf.readBytes(all);
            assertFalse(contains(all, mdp.getBytes(StandardCharsets.UTF_8)));
            assertFalse(contains(all, mdp.getBytes(StandardCharsets.UTF_16BE)));
        }
    }

    @Test
    void tableauxDeTailleInattendueRefuses() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeBytes(new byte[31]);
        assertThrows(DecoderException.class, () -> C2SRegister.decode(buf));
    }
}
