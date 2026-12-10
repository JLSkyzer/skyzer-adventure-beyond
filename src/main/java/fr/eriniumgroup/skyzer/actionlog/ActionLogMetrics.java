package fr.eriniumgroup.skyzer.actionlog;

/**
 * Temps passé par le journal sur le fil du serveur : chaque écouteur ajoute sa durée, la fin de tick la range dans
 * une fenêtre glissante. Fil du serveur uniquement.
 */
public final class ActionLogMetrics {

    public static final int WINDOW = 1200;

    private final long[] ticks = new long[WINDOW];
    private int next;
    private int size;
    private long current;
    private long events;

    public void add(long nanos) {
        current += nanos;
        events++;
    }

    public void endTick() {
        ticks[next] = current;
        next = (next + 1) % WINDOW;
        size = Math.min(size + 1, WINDOW);
        current = 0;
    }

    public double avgMsPerTick() {
        long sum = 0;
        for (int i = 0; i < size; i++) {
            sum += ticks[i];
        }
        return size == 0 ? 0 : sum / 1e6 / size;
    }

    public double maxMsPerTick() {
        long max = 0;
        for (int i = 0; i < size; i++) {
            max = Math.max(max, ticks[i]);
        }
        return max / 1e6;
    }

    public long events() {
        return events;
    }
}
