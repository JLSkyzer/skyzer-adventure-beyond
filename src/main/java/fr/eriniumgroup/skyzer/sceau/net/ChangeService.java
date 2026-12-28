package fr.eriniumgroup.skyzer.sceau.net;

import fr.eriniumgroup.skyzer.sceau.SceauConfig;
import fr.eriniumgroup.skyzer.sceau.SceauState;
import fr.eriniumgroup.skyzer.sceau.account.SceauAccount;
import fr.eriniumgroup.skyzer.sceau.crypto.Credentials;
import fr.eriniumgroup.skyzer.sceau.crypto.ScramMath;
import fr.eriniumgroup.skyzer.sceau.net.Msgs.*;
import net.minecraft.server.level.ServerPlayer;

import java.security.SecureRandom;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Changement de mot de passe en jeu : un défi par joueur, invalidé après usage ou après 60 s. */
public final class ChangeService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long VALIDITY_MS = 60_000;

    private record Pending(byte[] serverNonce, byte[] newSalt, int newIterations, long expires) {}

    private static final Map<UUID, Pending> PENDING = new ConcurrentHashMap<>();

    private ChangeService() {}

    /** Résultat : défi à envoyer, ou vide si le joueur n'a pas de compte (Sceau inactif pour lui). */
    public static Optional<S2CChangeChallenge> begin(ServerPlayer p, String messageKey, long now) {
        if (!SceauState.isOpen()) {
            return Optional.empty();
        }
        Optional<SceauAccount> a = SceauState.get().accounts().byName(p.getGameProfile().getName());
        if (a.isEmpty() || a.get().credentials().isEmpty()) {
            return Optional.empty();
        }
        Credentials c = a.get().credentials().get();
        byte[] nonce = new byte[ScramMath.NONCE_BYTES], newSalt = new byte[ScramMath.SALT_BYTES];
        RANDOM.nextBytes(nonce);
        RANDOM.nextBytes(newSalt);
        int it = SceauConfig.ITERATIONS.get();
        PENDING.put(p.getUUID(), new Pending(nonce, newSalt, it, now + VALIDITY_MS));
        return Optional.of(new S2CChangeChallenge(c.salt(), c.iterations(), nonce, newSalt, it, SceauConfig.MIN_PASSWORD_LENGTH.get(), messageKey));
    }

    /** Traite la réponse. {@code tooMany} vrai : le joueur doit être déconnecté. */
    public record Outcome(S2CChangeResult result, boolean tooMany) {}

    public static Outcome handle(ServerPlayer p, String ip, C2SChange m, long now) {
        Pending pend = PENDING.remove(p.getUUID());
        if (pend == null || now > pend.expires) {
            return new Outcome(new S2CChangeResult(false, "timeout"), false);
        }
        SceauState st = SceauState.get();
        Optional<SceauAccount> a = st.accounts().byName(p.getGameProfile().getName());
        if (a.isEmpty() || a.get().credentials().isEmpty()) {
            return new Outcome(new S2CChangeResult(false, "timeout"), false);
        }
        Credentials c = a.get().credentials().get();
        byte[] auth = ScramMath.authMessage(a.get().name(), c.salt(), c.iterations(), pend.serverNonce, m.clientNonce());
        if (!ScramMath.verifyProof(c.storedKey(), auth, m.proofOfCurrent())) {
            boolean locked = st.failed(ip, a.get().name());
            return new Outcome(new S2CChangeResult(false, "wrong_password"), locked);
        }
        st.succeeded(ip, a.get().name());
        st.accounts().put(a.get().withCredentials(new Credentials(pend.newSalt, pend.newIterations, m.newStoredKey(), m.newServerKey())));
        return new Outcome(new S2CChangeResult(true, "changed"), false);
    }
}
