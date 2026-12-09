package fr.eriniumgroup.skyzer.sceau.crypto;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class ScramTest {

    private static byte[] b64(String s) {
        return Base64.getDecoder().decode(s);
    }

    private static String b64(byte[] b) {
        return Base64.getEncoder().encodeToString(b);
    }

    private static byte[] filled(int n, int v) {
        byte[] b = new byte[n];
        Arrays.fill(b, (byte) v);
        return b;
    }

    // Vecteur de la RFC 7677 §3 (SCRAM-SHA-256, 4096 itérations).
    static final String AUTH = "n=user,r=rOprNGfwEbeRWgbNEkqO,"
            + "r=rOprNGfwEbeRWgbNEkqO%hvYDpWUa2RaTCAfuxFIlj)hNlF$k0,s=W22ZaJ0SNY7soEsUEjb6gQ==,i=4096,"
            + "c=biws,r=rOprNGfwEbeRWgbNEkqO%hvYDpWUa2RaTCAfuxFIlj)hNlF$k0";

    @Test
    void vecteurRfc7677() {
        byte[] sp = ScramMath.saltedPassword("pencil", b64("W22ZaJ0SNY7soEsUEjb6gQ=="), 4096);
        byte[] ck = ScramMath.clientKey(sp);
        byte[] auth = AUTH.getBytes(StandardCharsets.UTF_8);
        assertEquals("dHzbZapWIk4jUhN+Ute9ytag9zjfMHgsqmmiz7AndVQ=", b64(ScramMath.clientProof(ck, auth)));
        assertEquals("6rriTRBi23WpRR/wtup+mMhUZUn/dB5nLTJRsjl95G4=", b64(ScramMath.serverSignature(ScramMath.serverKey(sp), auth)));
    }

    @Test
    void preuveAccepteeEtRefusee() {
        byte[] salt = new byte[16], sn = new byte[32], cn = new byte[32];
        sn[0] = 1;
        cn[0] = 2;
        Credentials c = ScramClient.register("motdepasse", salt, 210_000);
        byte[] auth = ScramMath.authMessage("Steve", salt, 210_000, sn, cn);
        assertTrue(ScramMath.verifyProof(c.storedKey(), auth, ScramClient.prove("motdepasse", "Steve", salt, 210_000, sn, cn).clientProof()));
        assertFalse(ScramMath.verifyProof(c.storedKey(), auth, ScramClient.prove("motdepassf", "Steve", salt, 210_000, sn, cn).clientProof()));
        byte[] autreNonce = sn.clone();
        autreNonce[1] = 9; // rejeu d'une preuve sur un autre défi
        assertFalse(ScramMath.verifyProof(c.storedKey(), ScramMath.authMessage("Steve", salt, 210_000, autreNonce, cn),
                ScramClient.prove("motdepasse", "Steve", salt, 210_000, sn, cn).clientProof()));
        assertFalse(ScramMath.verifyProof(c.storedKey(), ScramMath.authMessage("steve", salt, 210_000, sn, cn),
                ScramClient.prove("motdepasse", "Steve", salt, 210_000, sn, cn).clientProof())); // nom lié à la preuve
    }

    @Test
    void normalisationNfc() {
        byte[] salt = new byte[16];
        assertArrayEquals(ScramMath.saltedPassword("\u00e9t\u00e9", salt, 4096), ScramMath.saltedPassword("e\u0301te\u0301", salt, 4096));
        assertFalse(Arrays.equals(ScramMath.saltedPassword("abc ", salt, 4096), ScramMath.saltedPassword("abc", salt, 4096)));
    }

    @Test
    void iterationsTropBassesRefusees() {
        assertThrows(IllegalArgumentException.class, () -> ScramClient.prove("x", "Steve", new byte[16], 209_999, new byte[32], new byte[32]));
        assertThrows(IllegalArgumentException.class, () -> ScramClient.register("x", new byte[16], 4096));
    }

    @Test
    void taillesInvalidesRefusees() {
        assertThrows(IllegalArgumentException.class, () -> new Credentials(new byte[15], 210_000, new byte[32], new byte[32]));
        assertThrows(IllegalArgumentException.class, () -> new Credentials(new byte[16], 210_000, new byte[31], new byte[32]));
        assertThrows(IllegalArgumentException.class, () -> new Credentials(new byte[16], 1000, new byte[32], new byte[32]));
    }

    @Test
    void toStringSansSecret() {
        Credentials c = new Credentials(new byte[16], 210_000, filled(32, 0x41), filled(32, 0x42));
        assertEquals("Credentials[iterations=210000]", c.toString());
    }
}
