package fr.eriniumgroup.skyzer.sceau.policy;

import fr.eriniumgroup.skyzer.sceau.SceauRules;
import fr.eriniumgroup.skyzer.sceau.account.SceauAccount;

import java.util.Optional;

/** Décision d'entrée d'un joueur, pure : ordre des contrôles fixé par le plan (M1, tâche 2). */
public final class SceauGate {

    public enum Outcome {
        REFUSE_STORE_BROKEN, REFUSE_INVALID_NAME, REFUSE_IP_LOCKED, REFUSE_NAME_CASE, REFUSE_TOO_MANY_ACCOUNTS, REFUSE_NO_CODE,
        ACCEPT_SESSION, ASK_LOGIN, ASK_REGISTER, ASK_RESET
    }

    public record Decision(Outcome outcome, String registeredName, long lockRemainingMillis) {}

    private SceauGate() {}

    public static Decision decide(String name, String ip, long now, Optional<SceauAccount> account, int accountsOnIp,
                                  boolean bypassIpLimit, IpGuard.Status ipStatus, boolean storeBroken, SceauRules rules) {
        if (storeBroken) {
            return new Decision(Outcome.REFUSE_STORE_BROKEN, "", 0);
        }
        if (!NamePolicy.valid(name)) {
            return new Decision(Outcome.REFUSE_INVALID_NAME, "", 0);
        }
        if (ipStatus.locked()) {
            return new Decision(Outcome.REFUSE_IP_LOCKED, "", ipStatus.remainingMillis());
        }
        if (account.isPresent()) {
            SceauAccount a = account.get();
            if (NamePolicy.caseConflict(name, a.name())) {
                return new Decision(Outcome.REFUSE_NAME_CASE, a.name(), 0);
            }
            if (a.credentials().isEmpty()) {
                // jamais une inscription libre : le premier venu prendrait le compte
                return new Decision(a.resetCode().isPresent() ? Outcome.ASK_RESET : Outcome.REFUSE_NO_CODE, a.name(), 0);
            }
            return new Decision(SessionPolicy.valid(a, ip, now, rules.sessionMillis()) ? Outcome.ACCEPT_SESSION : Outcome.ASK_LOGIN, a.name(), 0);
        }
        if (rules.maxAccountsPerIp() > 0 && accountsOnIp >= rules.maxAccountsPerIp() && !bypassIpLimit) {
            return new Decision(Outcome.REFUSE_TOO_MANY_ACCOUNTS, "", 0);
        }
        return new Decision(Outcome.ASK_REGISTER, "", 0);
    }
}
