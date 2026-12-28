package fr.eriniumgroup.skyzer.sceau.crypto;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;

/** Code à usage unique qui rouvre un compte remis à zéro. Le serveur n'en garde que l'empreinte. */
public final class ResetCode {

    /** Sans 0, O, 1, I ni L : le code se dicte à la voix. */
    private static final String LETTERS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int LENGTH = 10;
    public static final int MAX_TYPED = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private ResetCode() {}

    /** Un code neuf, en deux groupes. */
    public static String create() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < LENGTH; i++) {
            b.append(i == LENGTH / 2 ? "-" : "").append(LETTERS.charAt(RANDOM.nextInt(LETTERS.length())));
        }
        return b.toString();
    }

    /** Casse, espaces et tirets ne comptent pas. */
    public static String hash(String typed) {
        String clean = typed.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        return Base64.getEncoder().encodeToString(ScramMath.sha256(("skyzer_beyond/reset/" + clean).getBytes(StandardCharsets.UTF_8)));
    }

    public static boolean matches(String typed, String hash) {
        return MessageDigest.isEqual(hash(typed).getBytes(StandardCharsets.UTF_8), hash.getBytes(StandardCharsets.UTF_8));
    }
}
