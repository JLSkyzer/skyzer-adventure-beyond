package fr.eriniumgroup.skyzer.chronicles.progress;

import net.minecraft.nbt.CompoundTag;

import java.util.Arrays;

/** Avancement d'une quête pour une équipe. */
public final class QuestProgress {

    public long[] counters = new long[0];
    public int completions;
    /** Millisecondes depuis l'époque. */
    public long lastCompletedAt;
    public boolean complete;

    public void ensureSize(int objectives) {
        if (counters.length < objectives) {
            counters = Arrays.copyOf(counters, objectives);
        }
    }

    public long counter(int index) {
        return index >= 0 && index < counters.length ? counters[index] : 0;
    }

    public boolean started() {
        return Arrays.stream(counters).anyMatch(c -> c > 0);
    }

    public void restart() {
        Arrays.fill(counters, 0);
        complete = false;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putLongArray("counters", counters);
        t.putInt("completions", completions);
        t.putLong("lastCompletedAt", lastCompletedAt);
        t.putBoolean("complete", complete);
        return t;
    }

    public static QuestProgress load(CompoundTag t) {
        QuestProgress p = new QuestProgress();
        p.counters = t.getLongArray("counters");
        p.completions = t.getInt("completions");
        p.lastCompletedAt = t.getLong("lastCompletedAt");
        p.complete = t.getBoolean("complete");
        return p;
    }
}
