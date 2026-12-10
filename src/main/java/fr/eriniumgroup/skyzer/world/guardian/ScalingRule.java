package fr.eriniumgroup.skyzer.world.guardian;

/** Mise à l'échelle d'un combat selon le nombre de joueurs présents. */
public record ScalingRule(double hpPerExtraPlayer, double damagePerExtraPlayer, int maxPlayers) {

    private int extra(int players) {
        return Math.max(1, Math.min(players, maxPlayers)) - 1;
    }

    public double hpMultiplier(int players) {
        return 1 + hpPerExtraPlayer * extra(players);
    }

    public double damageMultiplier(int players) {
        return 1 + damagePerExtraPlayer * extra(players);
    }
}
