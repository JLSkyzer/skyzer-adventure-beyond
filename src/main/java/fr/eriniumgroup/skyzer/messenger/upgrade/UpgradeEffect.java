package fr.eriniumgroup.skyzer.messenger.upgrade;

import java.util.function.ToDoubleFunction;

/**
 * Effet d'un objet d'amélioration (contrat, consommé aussi par M15). {@code amount} selon {@code kind} : SPEED =
 * multiplicateur de vitesse ; CARGO = piles de soute ; SWARM = Messagers en plus par objet ; DIM_JUMP = pourcentage de la
 * pénalité inter-dimension conservé (0 à 100). {@code level} : 1 à 3 pour les paliers, 4 et plus pour les « ultimes ».
 */
public record UpgradeEffect(UpgradeKind kind, int level, ToDoubleFunction<UpgradeSettings> amount) {

    /** Paliers de base, valeur lue dans la configuration. */
    public static UpgradeEffect tier(UpgradeKind kind, int level) {
        int i = Math.max(0, Math.min(2, level - 1));
        return new UpgradeEffect(kind, level, switch (kind) {
            case SPEED -> s -> s.speedMultipliers()[i];
            case CARGO -> s -> s.cargoStacks()[i];
            case SWARM -> s -> 1;
            case DIM_JUMP -> s -> s.dimJumpPercent();
        });
    }
}
