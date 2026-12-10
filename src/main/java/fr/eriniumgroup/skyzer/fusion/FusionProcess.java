package fr.eriniumgroup.skyzer.fusion;

/**
 * Avancement d'une fusion, sans monde ni objet. Mana et énergie sont prélevés au fil des ticks ; une entrée qui
 * manque met en pause sans rien perdre.
 */
public final class FusionProcess {

    public record Requirement(long mana, long energy, int minRpm, int time) {
    }

    public enum TickResult {
        PROGRESSED, STALLED_MANA, STALLED_ENERGY, STALLED_ROTATION, STALLED_OUTPUT, DONE
    }

    private final Requirement requirement;
    private int progress;
    private long manaToConsume;
    private long energyToConsume;

    public FusionProcess(Requirement requirement) {
        this.requirement = requirement;
    }

    public static long perTick(long total, int time) {
        return (total + time - 1) / time;
    }

    private long due(long total) {
        long done = Math.min(total, perTick(total, requirement.time()) * progress);
        return Math.min(perTick(total, requirement.time()), total - done);
    }

    public TickResult tick(long manaAvailable, long energyAvailable, float rpm, boolean overstressed,
                           boolean outputHasRoom) {
        manaToConsume = 0;
        energyToConsume = 0;
        boolean last = progress + 1 >= requirement.time();
        if (last && !outputHasRoom) {
            return TickResult.STALLED_OUTPUT;
        }
        if (requirement.minRpm() > 0 && (overstressed || Math.abs(rpm) < requirement.minRpm())) {
            return TickResult.STALLED_ROTATION;
        }
        long mana = due(requirement.mana());
        if (manaAvailable < mana) {
            return TickResult.STALLED_MANA;
        }
        long energy = due(requirement.energy());
        if (energyAvailable < energy) {
            return TickResult.STALLED_ENERGY;
        }
        manaToConsume = mana;
        energyToConsume = energy;
        progress++;
        return last ? TickResult.DONE : TickResult.PROGRESSED;
    }

    /** Mana à prélever pour le dernier {@link #tick} (0 s'il n'a pas avancé). */
    public long manaToConsume() {
        return manaToConsume;
    }

    public long energyToConsume() {
        return energyToConsume;
    }

    public int progress() {
        return progress;
    }

    public Requirement requirement() {
        return requirement;
    }

    public void restore(int saved) {
        progress = Math.max(0, Math.min(saved, requirement.time() - 1));
    }
}
