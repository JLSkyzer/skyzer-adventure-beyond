package fr.eriniumgroup.skyzer.spawn.event;

import java.util.List;

/** État d'un événement du monde à un instant donné. */
public record WorldEventStatus(String id, String dimension, State state, long ticksUntilStart) {

    public enum State { CALM, IMMINENT, RUNNING }

    /** Un démarrage dans moins de 5 minutes (6 000 ticks) est imminent. */
    public static final long IMMINENT_TICKS = 6_000;

    public static State of(boolean running, long nextStartTick, long now) {
        if (running) {
            return State.RUNNING;
        }
        long left = nextStartTick - now;
        return left > 0 && left <= IMMINENT_TICKS ? State.IMMINENT : State.CALM;
    }

    /** L'état le plus « fort » : RUNNING avant IMMINENT avant CALM. */
    public static State overall(List<WorldEventStatus> statuses) {
        State best = State.CALM;
        for (WorldEventStatus s : statuses) {
            if (s.state().ordinal() > best.ordinal()) {
                best = s.state();
            }
        }
        return best;
    }
}
