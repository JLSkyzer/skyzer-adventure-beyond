package fr.eriniumgroup.skyzer.chronicles.progress;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Avancement d'une quête pour une équipe. */
public final class QuestProgress {

    public long[] counters = new long[0];
    public int completions;
    /** Millisecondes depuis l'époque. */
    public long lastCompletedAt;
    public boolean complete;
    /** Complétion dont la part de l'Équipage est déjà dans sa Caisse. */
    public int crewPaid;
    /** Clé d'objectif de chaque compteur ; {@code null} : données d'avant les clés (lues par rang). */
    @Nullable
    private List<String> keys;
    /** Objectifs d'état qui ont servi à terminer la quête : ils doivent redevenir faux avant de recompter. */
    private final Set<String> held = new LinkedHashSet<>();

    /** Range les compteurs dans l'ordre actuel des objectifs ; vrai si quelque chose a changé. */
    public boolean align(List<String> current) {
        if (counters.length == current.size() && (keys == current || current.equals(keys))) {
            keys = current; // la même liste la fois suivante : plus rien à comparer
            return false;
        }
        long[] next = new long[current.size()];
        for (int i = 0; i < next.length; i++) {
            next[i] = counter(keys == null ? i : keys.indexOf(current.get(i)));
        }
        counters = next;
        keys = current;
        held.retainAll(keys);
        return true;
    }

    /** Un objectif change de clé sans changer d'identité (identifiant attribué par l'éditeur). */
    public void rename(Map<String, String> oldToNew) {
        if (keys != null) {
            keys = keys.stream().map(k -> oldToNew.getOrDefault(k, k)).toList();
        }
        List<String> kept = held.stream().map(k -> oldToNew.getOrDefault(k, k)).toList();
        held.clear();
        held.addAll(kept);
    }

    /** Vrai si au moins un objectif attend de redevenir faux. */
    public boolean holding() {
        return !held.isEmpty();
    }

    public boolean held(int index) {
        return keys != null && index >= 0 && index < keys.size() && held.contains(keys.get(index));
    }

    public void hold(int index) {
        if (keys != null && index >= 0 && index < keys.size()) {
            held.add(keys.get(index));
        }
    }

    public boolean release(int index) {
        return held(index) && held.remove(keys.get(index));
    }

    public void ensureSize(int objectives) {
        if (counters.length < objectives) {
            counters = Arrays.copyOf(counters, objectives);
        }
    }

    public long counter(int index) {
        return index >= 0 && index < counters.length ? counters[index] : 0;
    }

    public boolean started() {
        for (long c : counters) {
            if (c > 0) {
                return true;
            }
        }
        return false;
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
        t.putInt("crewPaid", crewPaid);
        if (keys != null) {
            t.put("keys", strings(keys));
            t.put("held", strings(held));
        }
        return t;
    }

    public static QuestProgress load(CompoundTag t) {
        QuestProgress p = new QuestProgress();
        p.counters = t.getLongArray("counters");
        p.completions = t.getInt("completions");
        p.lastCompletedAt = t.getLong("lastCompletedAt");
        p.complete = t.getBoolean("complete");
        p.crewPaid = t.getInt("crewPaid");
        if (t.contains("keys", Tag.TAG_LIST)) {
            p.keys = t.getList("keys", Tag.TAG_STRING).stream().map(Tag::getAsString).toList();
            t.getList("held", Tag.TAG_STRING).forEach(k -> p.held.add(k.getAsString()));
        }
        return p;
    }

    private static ListTag strings(Iterable<String> values) {
        ListTag list = new ListTag();
        values.forEach(v -> list.add(StringTag.valueOf(v)));
        return list;
    }
}
