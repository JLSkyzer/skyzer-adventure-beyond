package fr.eriniumgroup.skyzer.sceau.policy;

import fr.eriniumgroup.skyzer.sceau.account.SceauAccount;

/** Session : même IP et reconnexion dans le délai, mesuré depuis la dernière authentification ou le dernier départ. */
public final class SessionPolicy {

    private SessionPolicy() {}

    public static boolean valid(SceauAccount a, String ip, long now, long sessionMillis) {
        return a.credentials().isPresent() && ip.equals(a.lastIp())
                && now - Math.max(a.lastAuthAt(), a.lastSeenAt()) <= sessionMillis;
    }
}
