package fr.eriniumgroup.skyzer.sceau.policy;

import fr.eriniumgroup.skyzer.sceau.SceauRules;
import fr.eriniumgroup.skyzer.sceau.crypto.ScramMath;

import java.util.function.IntFunction;

/** État d'une attente d'authentification : nonce du défi, sel d'inscription, délai maximal et rythme des pings. */
public final class LoginSession {

    private static final long PING_EVERY = 10_000L;

    private final String name;
    private final String ip;
    private final SceauGate.Outcome mode;
    private final long startedAt;
    private final SceauRules rules;
    private final IntFunction<byte[]> random;
    private byte[] nonce;
    private byte[] salt;
    private long lastPing;

    public LoginSession(String name, String ip, SceauGate.Outcome mode, long startedAt, SceauRules rules, IntFunction<byte[]> random) {
        this.name = name;
        this.ip = ip;
        this.mode = mode;
        this.startedAt = startedAt;
        this.rules = rules;
        this.random = random;
        this.lastPing = startedAt;
        this.nonce = random.apply(ScramMath.NONCE_BYTES);
    }

    public String name() {
        return name;
    }

    public String ip() {
        return ip;
    }

    public SceauGate.Outcome mode() {
        return mode;
    }

    public byte[] serverNonce() {
        return nonce.clone();
    }

    public byte[] newSalt() {
        if (salt == null) {
            salt = random.apply(ScramMath.SALT_BYTES);
        }
        return salt.clone();
    }

    public void renewNonce() {
        nonce = random.apply(ScramMath.NONCE_BYTES);
    }

    public boolean expired(long now) {
        return now - startedAt >= rules.timeoutMillis();
    }

    public long remainingMillis(long now) {
        return Math.max(0, rules.timeoutMillis() - (now - startedAt));
    }

    public boolean pingDue(long now) {
        return now - lastPing >= PING_EVERY;
    }

    public void pinged(long now) {
        lastPing = now;
    }
}
