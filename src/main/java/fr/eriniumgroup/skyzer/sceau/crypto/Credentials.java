package fr.eriniumgroup.skyzer.sceau.crypto;

import java.util.Arrays;

/** Vérifieur d'un compte : sel, itérations, {@code StoredKey}, {@code ServerKey}. Jamais de mot de passe. */
public record Credentials(byte[] salt, int iterations, byte[] storedKey, byte[] serverKey) {

    public Credentials {
        if (salt == null || salt.length != ScramMath.SALT_BYTES) {
            throw new IllegalArgumentException("sel de taille invalide");
        }
        if (iterations < ScramMath.MIN_ITERATIONS) {
            throw new IllegalArgumentException("itérations insuffisantes : " + iterations);
        }
        if (storedKey == null || storedKey.length != ScramMath.KEY_BYTES || serverKey == null || serverKey.length != ScramMath.KEY_BYTES) {
            throw new IllegalArgumentException("clé de taille invalide");
        }
        salt = salt.clone();
        storedKey = storedKey.clone();
        serverKey = serverKey.clone();
    }

    @Override
    public byte[] salt() {
        return salt.clone();
    }

    @Override
    public byte[] storedKey() {
        return storedKey.clone();
    }

    @Override
    public byte[] serverKey() {
        return serverKey.clone();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Credentials c && iterations == c.iterations && Arrays.equals(salt, c.salt)
                && Arrays.equals(storedKey, c.storedKey) && Arrays.equals(serverKey, c.serverKey);
    }

    @Override
    public int hashCode() {
        return 31 * (31 * (31 * Arrays.hashCode(salt) + iterations) + Arrays.hashCode(storedKey)) + Arrays.hashCode(serverKey);
    }

    /** Jamais d'octets dans un journal. */
    @Override
    public String toString() {
        return "Credentials[iterations=" + iterations + "]";
    }
}
