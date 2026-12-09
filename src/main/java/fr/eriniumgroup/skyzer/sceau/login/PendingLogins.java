package fr.eriniumgroup.skyzer.sceau.login;

import com.mojang.authlib.GameProfile;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.sceau.SceauConfig;
import fr.eriniumgroup.skyzer.sceau.SceauRules;
import fr.eriniumgroup.skyzer.sceau.SceauState;
import fr.eriniumgroup.skyzer.sceau.account.SceauAccount;
import fr.eriniumgroup.skyzer.sceau.crypto.Credentials;
import fr.eriniumgroup.skyzer.sceau.crypto.ScramMath;
import fr.eriniumgroup.skyzer.sceau.login.msg.*;
import fr.eriniumgroup.skyzer.sceau.policy.SceauGate;
import io.netty.util.AttributeKey;
import net.minecraft.network.Connection;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/** Connexions en attente d'une preuve ou d'une inscription. Aucun secret (sel, nonce, preuve, clé) n'est journalisé. */
public final class PendingLogins {

    private static final Logger LOG = LogManager.getLogger("skyzer-sceau");
    private static final PendingLogins INSTANCE = new PendingLogins();
    /** Issue constatée sur le canal : "login", "new" ou "session" ; lue à l'entrée en jeu. */
    public static final AttributeKey<String> VERIFIED = AttributeKey.valueOf("skyzer_sceau_verified");
    private static final SecureRandom RANDOM = new SecureRandom();

    private static final class Pending {
        final Connection c;
        final GameProfile profile;
        final CompletableFuture<Void> done;
        final String ip;
        final long deadline;
        SceauGate.Decision decision;
        byte[] salt;
        int iterations;
        byte[] serverNonce = new byte[32];
        int attemptsLeft;
        boolean challengeSent;
        long nextPing;
        int seq;
        Optional<SceauAccount> account = Optional.empty();

        Pending(Connection c, GameProfile p, CompletableFuture<Void> f, String ip, long deadline) {
            this.c = c;
            this.profile = p;
            this.done = f;
            this.ip = ip;
            this.deadline = deadline;
        }
    }

    private final Map<Connection, Pending> pending = new ConcurrentHashMap<>();

    public static PendingLogins get() {
        return INSTANCE;
    }

    public synchronized void start(Connection c, GameProfile p, SceauGate.Decision d, CompletableFuture<Void> f) {
        SceauRules rules = SceauConfig.rules();
        Pending s = new Pending(c, p, f, SceauState.ipOf(c), System.currentTimeMillis() + rules.timeoutMillis());
        s.decision = d;
        s.attemptsLeft = rules.maxAttempts();
        s.account = SceauState.get().accounts().byName(p.getName());
        if (d.outcome() == SceauGate.Outcome.ASK_LOGIN && s.account.flatMap(SceauAccount::credentials).isPresent()) {
            Credentials cr = s.account.get().credentials().get();
            s.salt = cr.salt();
            s.iterations = cr.iterations();
        } else {
            s.salt = new byte[ScramMath.SALT_BYTES];
            RANDOM.nextBytes(s.salt);
            s.iterations = rules.iterations();
        }
        pending.put(c, s);
    }

    private void challenge(Pending s, String messageKey) {
        RANDOM.nextBytes(s.serverNonce);
        boolean login = s.decision.outcome() == SceauGate.Outcome.ASK_LOGIN;
        int remaining = (int) Math.max(0, (s.deadline - System.currentTimeMillis()) / 1000);
        LoginWire.send(s.c, new S2CChallenge((byte) (login ? 1 : 0), s.profile.getName(), s.salt, s.iterations, s.serverNonce,
                s.attemptsLeft, remaining, SceauConfig.MIN_PASSWORD_LENGTH.get(), messageKey));
        s.challengeSent = true;
        s.nextPing = System.currentTimeMillis() + 10_000;
    }

    public synchronized void onProof(Connection c, C2SLoginProof m) {
        Pending s = pending.get(c);
        if (s == null || !s.challengeSent || s.decision.outcome() != SceauGate.Outcome.ASK_LOGIN || s.account.flatMap(SceauAccount::credentials).isEmpty()) {
            return;
        }
        SceauState st = SceauState.get();
        Credentials cr = s.account.get().credentials().get();
        byte[] auth = ScramMath.authMessage(s.account.get().name(), cr.salt(), cr.iterations(), s.serverNonce, m.clientNonce);
        if (ScramMath.verifyProof(cr.storedKey(), auth, m.proof)) {
            st.ipGuard().recordSuccess(s.ip);
            st.accounts().put(s.account.get().authenticated(System.currentTimeMillis(), s.ip));
            LoginWire.send(c, new S2CAccepted(ScramMath.serverSignature(cr.serverKey(), auth)));
            finish(s, "login");
            LOG.info("Sceau : {} connexion acceptée depuis {}", s.profile.getName(), s.ip);
        } else if (st.ipGuard().recordFailure(s.ip)) {
            LOG.info("Sceau : {} trop d'échecs depuis {}", s.profile.getName(), s.ip);
            pending.remove(c);
            LoginRefusal.refuse(c, Texts.tr("sceau.kick.too_many_attempts"));
            s.done.complete(null);
        } else {
            s.attemptsLeft = Math.max(0, s.attemptsLeft - 1);
            LOG.info("Sceau : {} mot de passe refusé depuis {}", s.profile.getName(), s.ip);
            challenge(s, "wrong_password");
        }
    }

    public synchronized void onRegister(Connection c, C2SRegister m) {
        Pending s = pending.get(c);
        if (s == null || !s.challengeSent || s.decision.outcome() != SceauGate.Outcome.ASK_REGISTER) {
            return;
        }
        SceauState st = SceauState.get();
        long now = System.currentTimeMillis();
        SceauGate.Decision again = SceauGate.decide(s.profile.getName(), s.ip, now, s.account,
                st.accounts().countByRegistrationIp(s.ip), fr.eriniumgroup.skyzer.sceau.SceauPerms.bypassIpLimit(serverOf(c), s.profile),
                st.ipGuard().status(s.ip), st.accounts().broken(), SceauConfig.rules());
        if (again.outcome() != SceauGate.Outcome.ASK_REGISTER) {
            pending.remove(c);
            LoginRefusal.refuse(c, NegotiationListener.reasonFor(again));
            s.done.complete(null);
            return;
        }
        Credentials cr = new Credentials(s.salt, s.iterations, m.storedKey, m.serverKey);
        SceauAccount a = s.account.map(x -> x.withCredentials(cr).authenticated(now, s.ip))
                .orElseGet(() -> new SceauAccount(s.profile.getName(), fr.eriniumgroup.skyzer.sceau.SceauPerms.withId(s.profile).getId(), Optional.of(cr), now, s.ip, now, now, s.ip));
        st.accounts().put(a);
        LoginWire.send(c, new S2CAccepted(new byte[0]));
        finish(s, "new");
        LOG.info("Sceau : {} inscrit depuis {}", s.profile.getName(), s.ip);
    }

    private static net.minecraft.server.MinecraftServer serverOf(Connection c) {
        return net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
    }

    public synchronized void onPong(Connection c, C2SPong m) {
        // Rien à faire : la lecture d'un message remet à zéro le délai de lecture de Forge.
    }

    private void finish(Pending s, String how) {
        s.c.channel().attr(VERIFIED).set(how);
        pending.remove(s.c);
        s.done.complete(null);
    }

    /** Fil serveur, fin de tick. */
    public synchronized void tick(long now) {
        for (Pending s : new ArrayList<>(pending.values())) {
            if (!s.c.isConnected()) {
                pending.remove(s.c);
                s.done.complete(null);
            } else if (now > s.deadline) {
                LOG.info("Sceau : {} délai dépassé depuis {}", s.profile.getName(), s.ip);
                pending.remove(s.c);
                LoginRefusal.refuse(s.c, Texts.tr("sceau.kick.timeout"));
                s.done.complete(null);
            } else if (!s.challengeSent) {
                if (SceauLoginNet.channel().isRemotePresent(s.c)) {
                    challenge(s, "");
                }
            } else if (now >= s.nextPing) {
                s.nextPing = now + 10_000;
                LoginWire.send(s.c, new S2CPing(s.seq++));
            }
        }
    }
}
