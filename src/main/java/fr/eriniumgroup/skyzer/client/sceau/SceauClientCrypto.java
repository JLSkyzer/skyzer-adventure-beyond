package fr.eriniumgroup.skyzer.client.sceau;

import fr.eriniumgroup.skyzer.sceau.crypto.Credentials;
import fr.eriniumgroup.skyzer.sceau.crypto.ScramClient;
import fr.eriniumgroup.skyzer.sceau.crypto.ScramMath;
import fr.eriniumgroup.skyzer.sceau.login.msg.C2SLoginProof;
import fr.eriniumgroup.skyzer.sceau.login.msg.C2SRegister;
import fr.eriniumgroup.skyzer.sceau.login.msg.S2CChallenge;

import java.security.SecureRandom;
import java.util.concurrent.CompletableFuture;

/** Calculs SCRAM côté client, hors du fil de rendu (PBKDF2 ≥ 210 000 itérations). Le mot de passe ne part jamais. */
final class SceauClientCrypto {

    /** Message à envoyer et signature serveur attendue (vide à l'inscription). */
    record Result(Object message, byte[] expectedServerSignature) {}

    private static final SecureRandom RANDOM = new SecureRandom();

    private SceauClientCrypto() {}

    static CompletableFuture<Result> compute(S2CChallenge ch, String password, String code) {
        return CompletableFuture.supplyAsync(() -> {
            if (ch.mode != S2CChallenge.LOGIN) {
                Credentials c = ScramClient.register(password, ch.salt, ch.iterations);
                return new Result(new C2SRegister(c.storedKey(), c.serverKey(), code), new byte[0]);
            }
            byte[] clientNonce = new byte[ScramMath.NONCE_BYTES];
            RANDOM.nextBytes(clientNonce);
            ScramClient.Proof p = ScramClient.prove(password, ch.name, ch.salt, ch.iterations, ch.serverNonce, clientNonce);
            return new Result(new C2SLoginProof(clientNonce, p.clientProof()), p.expectedServerSignature());
        });
    }
}
