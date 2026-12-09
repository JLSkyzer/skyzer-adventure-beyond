package fr.eriniumgroup.skyzer.sceau.policy;

import fr.eriniumgroup.skyzer.sceau.SceauRules;
import fr.eriniumgroup.skyzer.sceau.account.SceauAccount;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntFunction;

import static fr.eriniumgroup.skyzer.sceau.policy.SceauGate.Outcome.*;
import static org.junit.jupiter.api.Assertions.*;

class PolicyTest {

    static final SceauRules R = SceauRules.defaults();
    static final long H12 = 12L * 3_600_000;

    static SceauAccount account(String name, String ip, long auth, long seen) {
        return new SceauAccount(name, UUID.nameUUIDFromBytes(name.getBytes()),
                Optional.of(new fr.eriniumgroup.skyzer.sceau.crypto.Credentials(new byte[16], 210_000, new byte[32], new byte[32])),
                0, ip, auth, seen, ip);
    }

    static SceauAccount account(String name, String ip) {
        return account(name, ip, 0, 0);
    }

    static SceauGate.Decision decide(String name, String ip, Optional<SceauAccount> a, int onIp, boolean bypass) {
        return SceauGate.decide(name, ip, 1_000, a, onIp, bypass, new IpGuard.Status(false, 0, 0), false, R);
    }

    // ---------------------------------------------------------------- NamePolicy
    @Test
    void regex() {
        assertTrue(NamePolicy.valid("Steve"));
        assertTrue(NamePolicy.valid("a_1"));
        assertTrue(NamePolicy.valid("ABCDEFGHIJKLMNOP"));
        for (String n : new String[]{"ab", "ABCDEFGHIJKLMNOPQ", "St eve", "Stéve", "Ste-ve", ""}) {
            assertFalse(NamePolicy.valid(n), n);
        }
    }

    @Test
    void casse() {
        assertTrue(NamePolicy.caseConflict("steve", "Steve"));
        assertFalse(NamePolicy.caseConflict("Steve", "Steve"));
    }

    // ---------------------------------------------------------------- IpGuard
    @Test
    void verrouProgressif() {
        long[] now = {0};
        IpGuard g = new IpGuard(() -> now[0], R);
        for (int i = 0; i < 4; i++) {
            assertFalse(g.recordFailure("1.2.3.4"));
        }
        assertTrue(g.recordFailure("1.2.3.4"));
        assertEquals(new IpGuard.Status(true, 60_000, 1), g.status("1.2.3.4"));
        now[0] += 60_001;
        assertFalse(g.status("1.2.3.4").locked());
        for (int i = 0; i < 5; i++) {
            g.recordFailure("1.2.3.4");
        }
        assertEquals(300_000, g.status("1.2.3.4").remainingMillis());
        now[0] += 300_001;
        for (int i = 0; i < 5; i++) {
            g.recordFailure("1.2.3.4");
        }
        assertEquals(1_800_000, g.status("1.2.3.4").remainingMillis());
        now[0] += 1_800_001;
        for (int i = 0; i < 5; i++) {
            g.recordFailure("1.2.3.4");
        }
        assertEquals(1_800_000, g.status("1.2.3.4").remainingMillis()); // plafond 30 min
    }

    @Test
    void reconnexionNeRemetPasAZero() {
        IpGuard g = new IpGuard(() -> 0, R);
        for (int i = 0; i < 4; i++) {
            g.recordFailure("5.6.7.8");
        }
        assertTrue(g.recordFailure("5.6.7.8"));
    }

    @Test
    void succesEtOubli() {
        long[] now = {0};
        IpGuard g = new IpGuard(() -> now[0], R);
        for (int i = 0; i < 4; i++) {
            g.recordFailure("9.9.9.9");
        }
        g.recordSuccess("9.9.9.9");
        assertFalse(g.recordFailure("9.9.9.9"));
        for (int i = 0; i < 5; i++) {
            g.recordFailure("8.8.8.8");
        }
        now[0] += 24L * 3_600_000 + 60_001;
        for (int i = 0; i < 5; i++) {
            g.recordFailure("8.8.8.8");
        }
        assertEquals(1, g.status("8.8.8.8").level()); // niveau oublié après 24 h
    }

    // ---------------------------------------------------------------- SessionPolicy
    @Test
    void douzeHeures() {
        SceauAccount a = account("Steve", "1.2.3.4", 0, 1_000);
        assertTrue(SessionPolicy.valid(a, "1.2.3.4", 1_000 + H12, H12));
        assertFalse(SessionPolicy.valid(a, "1.2.3.4", 1_001 + H12, H12));
        assertFalse(SessionPolicy.valid(a, "4.3.2.1", 2_000, H12));
        assertFalse(SessionPolicy.valid(a.withoutCredentials(), "1.2.3.4", 2_000, H12));
    }

    // ---------------------------------------------------------------- SceauGate
    @Test
    void quatriemeInscriptionRefusee() {
        assertEquals(REFUSE_TOO_MANY_ACCOUNTS, decide("Nouveau", "1.2.3.4", Optional.empty(), 3, false).outcome());
        assertEquals(ASK_REGISTER, decide("Nouveau", "1.2.3.4", Optional.empty(), 3, true).outcome());
        SceauRules unlimited = new SceauRules(H12, 0, 5, 60_000, 210_000, 6, R.lockMillis(), R.lockResetMillis());
        assertEquals(ASK_REGISTER, SceauGate.decide("Nouveau", "1.2.3.4", 0, Optional.empty(), 50, false,
                new IpGuard.Status(false, 0, 0), false, unlimited).outcome());
    }

    @Test
    void casseRefusee() {
        SceauGate.Decision d = decide("steve", "1.2.3.4", Optional.of(account("Steve", "1.2.3.4")), 0, false);
        assertEquals(REFUSE_NAME_CASE, d.outcome());
        assertEquals("Steve", d.registeredName());
    }

    @Test
    void compteExistantDemandeLaPreuveMemeSiEnLigne() {
        assertEquals(ASK_LOGIN, decide("Steve", "6.6.6.6", Optional.of(account("Steve", "1.2.3.4")), 0, false).outcome());
    }

    @Test
    void ordreDesControles() {
        assertEquals(REFUSE_STORE_BROKEN, SceauGate.decide("Steve", "1.2.3.4", 0, Optional.empty(), 0, false,
                new IpGuard.Status(false, 0, 0), true, R).outcome());
        assertEquals(REFUSE_INVALID_NAME, decide("a", "1.2.3.4", Optional.empty(), 0, false).outcome());
        SceauGate.Decision locked = SceauGate.decide("Steve", "1.2.3.4", 0, Optional.empty(), 0, false,
                new IpGuard.Status(true, 42_000, 1), false, R);
        assertEquals(REFUSE_IP_LOCKED, locked.outcome());
        assertEquals(42_000, locked.lockRemainingMillis());
        assertEquals(ASK_REGISTER, decide("Steve", "1.2.3.4", Optional.of(account("Steve", "1.2.3.4").withoutCredentials()), 99, false).outcome());
        assertEquals(ACCEPT_SESSION, decide("Steve", "1.2.3.4", Optional.of(account("Steve", "1.2.3.4", 0, 500)), 0, false).outcome());
    }

    // ---------------------------------------------------------------- LoginSession
    static IntFunction<byte[]> counterNonces() {
        AtomicInteger c = new AtomicInteger();
        return n -> {
            byte[] b = new byte[n];
            Arrays.fill(b, (byte) c.incrementAndGet());
            return b;
        };
    }

    @Test
    void delaiEtPing() {
        LoginSession s = new LoginSession("Steve", "1.2.3.4", ASK_LOGIN, 0, R, counterNonces());
        assertFalse(s.expired(59_999));
        assertTrue(s.expired(60_000));
        assertEquals(1, s.remainingMillis(59_999));
        assertTrue(s.pingDue(10_000));
        s.pinged(10_000);
        assertFalse(s.pingDue(19_999));
        assertTrue(s.pingDue(20_000));
        byte[] n1 = s.serverNonce();
        s.renewNonce();
        assertFalse(Arrays.equals(n1, s.serverNonce()));
    }
}
