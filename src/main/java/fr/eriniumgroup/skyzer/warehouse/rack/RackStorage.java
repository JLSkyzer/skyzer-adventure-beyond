package fr.eriniumgroup.skyzer.warehouse.rack;

import java.util.function.ToIntFunction;

/**
 * Contenu d'un rack : 4 cases, un seul type d'objet par case, quantités en {@code long}. Règle pure : {@code K} est le type
 * d'objet, {@code maxStack} la taille de sa pile.
 */
public final class RackStorage<K> {

    public static final int SLOTS = 4;

    private final ToIntFunction<K> maxStack;
    private final Object[] keys = new Object[SLOTS];
    private final long[] counts = new long[SLOTS];
    private int stacksPerSlot;

    public RackStorage(int stacksPerSlot, ToIntFunction<K> maxStack) {
        this.stacksPerSlot = stacksPerSlot;
        this.maxStack = maxStack;
    }

    public RackStorage<K> copy() {
        RackStorage<K> c = new RackStorage<>(stacksPerSlot, maxStack);
        System.arraycopy(keys, 0, c.keys, 0, SLOTS);
        System.arraycopy(counts, 0, c.counts, 0, SLOTS);
        return c;
    }

    public void setStacksPerSlot(int stacks) {
        stacksPerSlot = stacks;
    }

    @SuppressWarnings("unchecked")
    public K key(int slot) {
        return (K) keys[slot];
    }

    public long count(int slot) {
        return counts[slot];
    }

    public void set(int slot, K key, long count) {
        keys[slot] = count > 0 ? key : null;
        counts[slot] = key == null ? 0 : Math.max(0, count);
    }

    public long capacity(K key) {
        return (long) stacksPerSlot * maxStack.applyAsInt(key);
    }

    public long count(K key) {
        long n = 0;
        for (int i = 0; i < SLOTS; i++) {
            n += key.equals(keys[i]) ? counts[i] : 0;
        }
        return n;
    }

    public boolean isEmpty() {
        for (long c : counts) {
            if (c > 0) {
                return false;
            }
        }
        return true;
    }

    /** Range ce qui tient : d'abord les cases du même objet, puis les vides. Rend la quantité rangée. */
    public long insert(K key, long n) {
        long left = n;
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            for (int i = 0; i < SLOTS && left > 0; i++) {
                if (pass == 0 ? key.equals(keys[i]) : keys[i] == null) {
                    left -= insert(i, key, left);
                }
            }
        }
        return n - left;
    }

    /** Range dans cette case seulement ; 0 si elle contient autre chose. */
    public long insert(int slot, K key, long n) {
        if (n <= 0 || keys[slot] != null && !key.equals(keys[slot])) {
            return 0;
        }
        long add = Math.min(n, Math.max(0, capacity(key) - counts[slot]));
        if (add > 0) {
            keys[slot] = key;
            counts[slot] += add;
        }
        return add;
    }

    /** Reprise après une coupure : remet au-delà de la capacité plutôt que de perdre. Rend ce qui n'a aucune case. */
    public long forceInsert(K key, long n) {
        long left = n - insert(key, n);
        for (int i = 0; i < SLOTS && left > 0; i++) {
            if (key.equals(keys[i])) {
                counts[i] += left;
                left = 0;
            }
        }
        return left;
    }

    /** Sort jusqu'à {@code n} objets, la dernière case d'abord. Rend la quantité sortie. */
    public long extract(K key, long n) {
        long left = n;
        for (int i = SLOTS - 1; i >= 0 && left > 0; i--) {
            if (key.equals(keys[i])) {
                left -= extract(i, left);
            }
        }
        return n - left;
    }

    public long extract(int slot, long n) {
        long out = Math.min(Math.max(0, n), counts[slot]);
        counts[slot] -= out;
        if (counts[slot] == 0) {
            keys[slot] = null;
        }
        return out;
    }
}
