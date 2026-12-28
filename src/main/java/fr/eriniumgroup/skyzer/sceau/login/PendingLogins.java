package fr.eriniumgroup.skyzer.sceau.login;

import com.mojang.authlib.GameProfile;
import fr.eriniumgroup.skyzer.core.text.Formats;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.sceau.SceauConfig;
import fr.eriniumgroup.skyzer.sceau.SceauPerms;
import fr.eriniumgroup.skyzer.sceau.SceauRules;
import fr.eriniumgroup.skyzer.sceau.SceauState;
import fr.eriniumgroup.skyzer.sceau.account.SceauAccount;
import fr.eriniumgroup.skyzer.sceau.crypto.Credentials;
import fr.eriniumgroup.skyzer.sceau.crypto.ResetCode;
import fr.eriniumgroup.skyzer.sceau.crypto.ScramMath;
import fr.eriniumgroup.skyzer.sceau.login.msg.*;
import fr.eriniumgroup.skyzer.sceau.policy.IpGuard;
import fr.eriniumgroup.skyzer.sceau.policy.SceauGate;
import io.netty.util.AttributeKey;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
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
    /** Fin de la visite précédente (ms), notée avant que cette connexion ne la remplace. */
    public static final AttributeKey<Long> PREVIOUS = AttributeKey.valueOf("skyzer_sceau_previous");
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
        Optional<Credentials> known = SceauState.get().accounts().byName(p.getName()).flatMap(SceauAccount::credentials);
        if (d.outcome() == SceauGate.Outcome.ASK_LOGIN && known.isPresent()) {
            Credentials cr = known.get();
            s.salt = cr.salt();
            s.iterations = cr.iterations();
        } else {
            s.salt = new byte[ScramMath.SALT_BYTES];
            RANDOM.nextBytes(s.salt);
            s.iterations = rules.iterations();
        }
        pending.put(c, s);
    }

    /** Connexions de cette adresse qui attendent encore une réponse. */
    public synchronized long waiting(String ip) {
        return pending.values().stream().filter(s -> s.ip.equals(ip) && s.c.isConnected()).count();
    }

    private void challenge(Pending s, String messageKey) {
        RANDOM.nextBytes(s.serverNonce);
        byte mode = switch (s.decision.outcome()) {
            case ASK_LOGIN -> S2CChallenge.LOGIN;
            case ASK_RESET -> S2CChallenge.RESET;
            default -> S2CChallenge.REGISTER;
        };
        int remaining = (int) Math.max(0, (s.deadline - System.currentTimeMillis()) / 1000);
        LoginWire.send(s.c, new S2CChallenge(mode, s.profile.getName(), s.salt, s.iterations, s.serverNonce,
                s.attemptsLeft, remaining, SceauConfig.MIN_PASSWORD_LENGTH.get(), messageKey));
        s.challengeSent = true;
        s.nextPing = System.currentTimeMillis() + 10_000;
    }

    public synchronized void onProof(Connection c, C2SLoginProof m) {
        Pending s = pending.get(c);
        if (s == null || !s.challengeSent || s.decision.outcome() != SceauGate.Outcome.ASK_LOGIN) {
            return;
        }
        SceauState st = SceauState.get();
        // relu à chaque réponse : le compte a pu être remis à zéro, ou verrouillé, pendant la saisie
        Optional<SceauAccount> now = st.accounts().byName(s.profile.getName());
        IpGuard.Status lock = st.lock(s.ip, s.profile.getName());
        if (now.flatMap(SceauAccount::credentials).isEmpty() || lock.locked()) {
            refuse(s, lock.locked() ? Texts.tr("sceau.kick.ip_locked", Formats.duration(lock.remainingMillis())) : Texts.tr("sceau.kick.cancelled"));
            return;
        }
        SceauAccount account = now.get();
        Credentials cr = account.credentials().get();
        byte[] auth = ScramMath.authMessage(account.name(), cr.salt(), cr.iterations(), s.serverNonce, m.clientNonce);
        if (ScramMath.verifyProof(cr.storedKey(), auth, m.proof)) {
            c.channel().attr(PREVIOUS).set(account.lastSeenAt());
            st.succeeded(s.ip, account.name());
            st.accounts().put(account.authenticated(System.currentTimeMillis(), s.ip));
            LoginWire.send(c, new S2CAccepted(ScramMath.serverSignature(cr.serverKey(), auth)));
            finish(s, "login");
            LOG.info("Sceau: {} login accepted from {}", s.profile.getName(), s.ip);
        } else {
            wrong(s, "wrong_password");
        }
    }

    private void wrong(Pending s, String key) {
        var accounts = SceauState.get().accounts();
        accounts.byName(s.profile.getName()).ifPresent(a -> accounts.put(a.withFailures(a.failures() + 1)));
        if (SceauState.get().failed(s.ip, s.profile.getName())) {
            LOG.info("Sceau: {} too many failures from {}", s.profile.getName(), s.ip);
            refuse(s, Texts.tr("sceau.kick.too_many_attempts"));
            return;
        }
        s.attemptsLeft = Math.max(0, s.attemptsLeft - 1);
        LOG.info("Sceau: {} {} from {}", s.profile.getName(), key, s.ip);
        challenge(s, key);
    }

    private void refuse(Pending s, Component reason) {
        pending.remove(s.c);
        LoginRefusal.refuse(s.c, reason);
    }

    /** Issue d'une inscription : {@code decision} dit pourquoi non ; {@code wrongCode} : le code du staff ne va pas. */
    public record Registration(boolean ok, boolean wrongCode, SceauGate.Decision decision) {}

    /** Inscrit ce joueur si, à cet instant, c'est toujours ce qu'on lui demande. */
    public static Registration register(GameProfile profile, String ip, SceauGate.Outcome asked, boolean bypass, Credentials cr, String code, long now) {
        SceauState st = SceauState.get();
        Optional<SceauAccount> known = st.accounts().byName(profile.getName());
        SceauGate.Decision d = SceauGate.decide(profile.getName(), ip, now, known, st.accounts().countByRegistrationIp(ip), bypass,
                st.lock(ip, profile.getName()), st.accounts().broken(), SceauConfig.rules());
        if (d.outcome() != asked || asked != SceauGate.Outcome.ASK_REGISTER && asked != SceauGate.Outcome.ASK_RESET) {
            return new Registration(false, false, d);
        }
        if (asked == SceauGate.Outcome.ASK_RESET && !ResetCode.matches(code, known.orElseThrow().resetCode().orElseThrow())) {
            return new Registration(false, true, d);
        }
        st.accounts().put(known.map(x -> x.withCredentials(cr).authenticated(now, ip))
                .orElseGet(() -> new SceauAccount(profile.getName(), SceauPerms.withId(profile).getId(), Optional.of(cr), now, ip, now, now, ip)));
        return new Registration(true, false, d);
    }

    public synchronized void onRegister(Connection c, C2SRegister m) {
        Pending s = pending.get(c);
        if (s == null || !s.challengeSent || s.decision.outcome() == SceauGate.Outcome.ASK_LOGIN) {
            return;
        }
        Registration r = register(s.profile, s.ip, s.decision.outcome(), SceauPerms.bypassIpLimit(serverOf(c), s.profile),
                new Credentials(s.salt, s.iterations, m.storedKey, m.serverKey), m.code, System.currentTimeMillis());
        if (r.wrongCode()) {
            wrong(s, "wrong_code");
            return;
        }
        if (!r.ok()) {
            refuse(s, NegotiationListener.reasonFor(r.decision()));
            return;
        }
        LoginWire.send(c, new S2CAccepted(new byte[0]));
        finish(s, "new");
        LOG.info("Sceau: {} registered from {}", s.profile.getName(), s.ip);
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
            } else if (now > s.deadline) {
                LOG.info("Sceau: {} timed out from {}", s.profile.getName(), s.ip);
                pending.remove(s.c);
                LoginRefusal.refuse(s.c, Texts.tr("sceau.kick.timeout"));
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
