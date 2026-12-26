package fr.eriniumgroup.skyzer.sceau.crypto;

/** Côté client : fabrique le vérifieur d'inscription et la preuve de connexion. Refuse toute dérivation trop faible. */
public final class ScramClient {

    public record Proof(byte[] clientProof, byte[] expectedServerSignature) {}

    private ScramClient() {}

    private static void check(byte[] salt, int iterations) {
        if (iterations < ScramMath.MIN_ITERATIONS) {
            throw new IllegalArgumentException("not enough iterations: " + iterations);
        }
        if (salt == null || salt.length != ScramMath.SALT_BYTES) {
            throw new IllegalArgumentException("invalid salt size");
        }
    }

    public static Credentials register(String password, byte[] salt, int iterations) {
        check(salt, iterations);
        byte[] sp = ScramMath.saltedPassword(password, salt, iterations);
        return new Credentials(salt, iterations, ScramMath.storedKey(ScramMath.clientKey(sp)), ScramMath.serverKey(sp));
    }

    public static Proof prove(String password, String name, byte[] salt, int iterations, byte[] serverNonce, byte[] clientNonce) {
        check(salt, iterations);
        if (serverNonce == null || serverNonce.length != ScramMath.NONCE_BYTES || clientNonce == null || clientNonce.length != ScramMath.NONCE_BYTES) {
            throw new IllegalArgumentException("invalid nonce size");
        }
        byte[] sp = ScramMath.saltedPassword(password, salt, iterations);
        byte[] auth = ScramMath.authMessage(name, salt, iterations, serverNonce, clientNonce);
        return new Proof(ScramMath.clientProof(ScramMath.clientKey(sp), auth), ScramMath.serverSignature(ScramMath.serverKey(sp), auth));
    }
}
