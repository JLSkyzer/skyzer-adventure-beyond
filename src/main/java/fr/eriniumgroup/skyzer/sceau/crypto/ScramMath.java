package fr.eriniumgroup.skyzer.sceau.crypto;

import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.text.Normalizer;

/**
 * Dérivations SCRAM-SHA-256 (RFC 5802, paramètres de la RFC 7677) : JCA seulement, aucune classe Minecraft, utilisable
 * côté client et côté serveur. Le serveur ne stocke que {@code StoredKey} et {@code ServerKey} ; une base volée ne
 * permet pas de se connecter (il faudrait {@code ClientKey}).
 */
public final class ScramMath {

    public static final int MIN_ITERATIONS = 210_000;
    public static final int SALT_BYTES = 16;
    public static final int NONCE_BYTES = 32;
    public static final int KEY_BYTES = 32;
    private static final String CONTEXT = "skyzer_beyond/sceau/1";

    private ScramMath() {}

    /** NFC, rien d'autre : pas de {@code trim}, l'espace final fait partie du mot de passe. */
    public static String normalize(String password) {
        return Normalizer.normalize(password, Normalizer.Form.NFC);
    }

    public static byte[] saltedPassword(String password, byte[] salt, int iterations) {
        char[] chars = normalize(password).toCharArray();
        PBEKeySpec spec = new PBEKeySpec(chars, salt, iterations, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2WithHmacSHA256 indisponible", e);
        } finally {
            spec.clearPassword();
            java.util.Arrays.fill(chars, '\0');
        }
    }

    public static byte[] hmac(byte[] key, byte[] data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 indisponible", e);
        }
    }

    public static byte[] sha256(byte[] data) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }

    public static byte[] clientKey(byte[] saltedPassword) {
        return hmac(saltedPassword, "Client Key".getBytes(StandardCharsets.UTF_8));
    }

    public static byte[] serverKey(byte[] saltedPassword) {
        return hmac(saltedPassword, "Server Key".getBytes(StandardCharsets.UTF_8));
    }

    public static byte[] storedKey(byte[] clientKey) {
        return sha256(clientKey);
    }

    private static byte[] xor(byte[] a, byte[] b) {
        byte[] out = new byte[a.length];
        for (int i = 0; i < a.length; i++) {
            out[i] = (byte) (a[i] ^ b[i]);
        }
        return out;
    }

    public static byte[] clientProof(byte[] clientKey, byte[] authMessage) {
        return xor(clientKey, hmac(storedKey(clientKey), authMessage));
    }

    public static boolean verifyProof(byte[] storedKey, byte[] authMessage, byte[] proof) {
        if (proof == null || proof.length != KEY_BYTES || storedKey.length != KEY_BYTES) {
            return false;
        }
        byte[] recovered = xor(proof, hmac(storedKey, authMessage));
        return MessageDigest.isEqual(sha256(recovered), storedKey);
    }

    public static byte[] serverSignature(byte[] serverKey, byte[] authMessage) {
        return hmac(serverKey, authMessage);
    }

    /** Message authentifié : lie la preuve au compte, au sel, aux itérations et aux deux nonces (pas de rejeu possible). */
    public static byte[] authMessage(String name, byte[] salt, int iterations, byte[] serverNonce, byte[] clientNonce) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(CONTEXT.getBytes(StandardCharsets.UTF_8));
        field(out, name.getBytes(StandardCharsets.UTF_8));
        field(out, salt);
        field(out, new byte[]{(byte) (iterations >>> 24), (byte) (iterations >>> 16), (byte) (iterations >>> 8), (byte) iterations});
        field(out, serverNonce);
        field(out, clientNonce);
        return out.toByteArray();
    }

    private static void field(ByteArrayOutputStream out, byte[] f) {
        out.writeBytes(new byte[]{(byte) (f.length >>> 24), (byte) (f.length >>> 16), (byte) (f.length >>> 8), (byte) f.length});
        out.writeBytes(f);
    }
}
