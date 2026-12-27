package fr.eriniumgroup.skyzer.warehouse.rack;

import java.util.function.ObjLongConsumer;
import java.util.function.ToIntFunction;

/**
 * Contenu d'un rack : 4 cases, un seul type d'objet par case, quantités en {@code long}. Règle pure : {@code K} est le type
 * d'objet, {@code maxStack} la taille de sa pile.
 */
public final class RackStorage<K> implements Shelf<K> {

    public static final int SLOTS = 4;

    private final ToIntFunction<K> maxStack;
    private final Object[] keys = new Object[SLOTS];
    private final long[] counts = new long[SLOTS];
    /** Cases réservées à leur objet, même vides. */
    private final boolean[] locked = new boolean[SLOTS];
    private int stacksPerSlot;

    public RackStorage(int stacksPerSlot, ToIntFunction<K> maxStack) {
        this.stacksPerSlot = stacksPerSlot;
        this.maxStack = maxStack;
    }

    @Override
    public RackStorage<K> copy() {
        RackStorage<K> c = new RackStorage<>(stacksPerSlot, maxStack);
        System.arraycopy(keys, 0, c.keys, 0, SLOTS);
        System.arraycopy(counts, 0, c.counts, 0, SLOTS);
        System.arraycopy(locked, 0, c.locked, 0, SLOTS);
        return c;
    }

    public int stacksPerSlot() {
        return stacksPerSlot;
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
        set(slot, key, count, false);
    }

    public void set(int slot, K key, long count, boolean reserved) {
        locked[slot] = reserved && key != null;
        keys[slot] = count > 0 || locked[slot] ? key : null;
        counts[slot] = key == null ? 0 : Math.max(0, count);
    }

    public boolean locked(int slot) {
        return locked[slot];
    }

    /** Réserve la case à l'objet qu'elle contient, ou la libère. Faux si la case n'a pas d'objet. */
    public boolean toggleLock(int slot) {
        if (keys[slot] == null) {
            return false;
        }
        locked[slot] = !locked[slot];
        if (!locked[slot] && counts[slot] == 0) {
            keys[slot] = null;
        }
        return true;
    }

    public long capacity(K key) {
        return (long) stacksPerSlot * maxStack.applyAsInt(key);
    }

    @Override
    public long count(K key) {
        long n = 0;
        for (int i = 0; i < SLOTS; i++) {
            n += key.equals(keys[i]) ? counts[i] : 0;
        }
        return n;
    }

    @Override
    public boolean wants(K key) {
        for (int i = 0; i < SLOTS; i++) {
            if (locked[i] && key.equals(keys[i])) {
                return true;
            }
        }
        return false;
    }

    /** Une ligne par case remplie. */
    @Override
    public void each(ObjLongConsumer<K> to) {
        for (int i = 0; i < SLOTS; i++) {
            if (counts[i] > 0) {
                to.accept(key(i), counts[i]);
            }
        }
    }

    @Override
    public boolean isEmpty() {
        for (long c : counts) {
            if (c > 0) {
                return false;
            }
        }
        return true;
    }

    /** Range ce qui tient : d'abord les cases du même objet, puis les vides. Rend la quantité rangée. */
    @Override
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
    @Override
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

    /** Sort jusqu'à {@code n} objets, la case la moins remplie d'abord : les cases se vident au lieu de rester à moitié. */
    @Override
    public long extract(K key, long n) {
        long left = Math.max(0, n);
        while (left > 0) {
            int from = -1;
            for (int i = SLOTS - 1; i >= 0; i--) {
                if (counts[i] > 0 && key.equals(keys[i]) && (from < 0 || counts[i] < counts[from])) {
                    from = i;
                }
            }
            if (from < 0) {
                break;
            }
            left -= extract(from, left);
        }
        return Math.max(0, n) - left;
    }

    public long extract(int slot, long n) {
        long out = Math.min(Math.max(0, n), counts[slot]);
        counts[slot] -= out;
        if (counts[slot] == 0 && !locked[slot]) {
            keys[slot] = null;
        }
        return out;
    }
}
