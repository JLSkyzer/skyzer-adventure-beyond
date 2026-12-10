package fr.eriniumgroup.skyzer.world.guardian;

/** Cadence d'une capacité ; le facteur (surchauffe) réduit la recharge qui suit un usage. */
public final class AbilityClock {

    private final int cooldownTicks;
    private long nextUse;

    public AbilityClock(int cooldownTicks) {
        this.cooldownTicks = cooldownTicks;
    }

    public boolean tryUse(long gameTime, double cooldownFactor) {
        if (gameTime < nextUse) {
            return false;
        }
        nextUse = gameTime + Math.round(cooldownTicks * cooldownFactor);
        return true;
    }

    public long nextUse() {
        return nextUse;
    }
}
