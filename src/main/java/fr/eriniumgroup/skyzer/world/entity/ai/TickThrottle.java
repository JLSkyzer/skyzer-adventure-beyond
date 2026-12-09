package fr.eriniumgroup.skyzer.world.entity.ai;

/** Cadence : {@link #ready} est vrai au premier appel, puis au plus une fois tous les {@code intervalTicks} (recherches de chemin, balayages). */
public final class TickThrottle {

    private final int interval;
    private long next = Long.MIN_VALUE;

    public TickThrottle(int intervalTicks) {
        if (intervalTicks < 1) {
            throw new IllegalArgumentException("intervalle < 1");
        }
        this.interval = intervalTicks;
    }

    public boolean ready(long gameTime) {
        if (gameTime < next) {
            return false;
        }
        next = gameTime + interval;
        return true;
    }

    public void reset() {
        next = Long.MIN_VALUE;
    }
}
