package fr.eriniumgroup.skyzer.essentials.kit;

import org.jetbrains.annotations.Nullable;

/** Règle pure du délai d'un kit. */
public final class KitClaims {

    private KitClaims() {}

    /** Millisecondes restantes ; {@code Long.MAX_VALUE} si le kit est à usage unique et déjà réclamé. */
    public static long remainingMillis(@Nullable Long lastClaim, long now, long cooldownSeconds) {
        if (lastClaim == null || cooldownSeconds == 0) {
            return 0;
        }
        if (cooldownSeconds < 0) {
            return Long.MAX_VALUE;
        }
        return Math.max(0, lastClaim + cooldownSeconds * 1000L - now);
    }
}
