package fr.eriniumgroup.skyzer.world.mount;

/** Battements d'ailes disponibles ; ils reviennent un à un au sol. */
public final class FlapStamina {

    private final int max;
    private final int recovery;
    private int remaining;
    private int ground;

    public FlapStamina(int max, int recoveryTicks) {
        this.max = Math.max(1, max);
        this.recovery = Math.max(1, recoveryTicks);
        this.remaining = this.max;
    }

    public boolean tryFlap() {
        if (remaining <= 0) {
            return false;
        }
        remaining--;
        ground = 0;
        return true;
    }

    public void tickOnGround() {
        if (remaining < max && ++ground >= recovery) {
            ground = 0;
            remaining++;
        }
    }

    public int remaining() {
        return remaining;
    }

    /** Valeur relue d'une sauvegarde, bornée. */
    public void restore(int value) {
        remaining = Math.max(0, Math.min(max, value));
    }
}
