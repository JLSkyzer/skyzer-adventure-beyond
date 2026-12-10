package fr.eriniumgroup.skyzer.messenger.auto;

import net.minecraftforge.energy.EnergyStorage;

/** Réserve d'énergie d'un terminal : se remplit par câble, n'en rend jamais. */
public class TerminalEnergy extends EnergyStorage {

    private final Runnable onChange;

    public TerminalEnergy(int capacity, int maxReceive, Runnable onChange) {
        super(capacity, maxReceive, 0);
        this.onChange = onChange;
    }

    @Override
    public int receiveEnergy(int max, boolean simulate) {
        int n = super.receiveEnergy(max, simulate);
        if (n > 0 && !simulate) {
            onChange.run();
        }
        return n;
    }

    public boolean tryConsume(int fe) {
        if (fe < 0 || energy < fe) {
            return false;
        }
        energy -= fe;
        onChange.run();
        return true;
    }

    public void setStored(int fe) {
        energy = Math.max(0, Math.min(capacity, fe));
    }
}
