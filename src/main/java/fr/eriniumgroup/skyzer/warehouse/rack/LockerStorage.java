package fr.eriniumgroup.skyzer.warehouse.rack;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.ObjLongConsumer;
import java.util.function.ToIntFunction;

/** Contenu d'un Casier : un objet par case, seulement ce qui ne s'empile pas. */
public final class LockerStorage<K> implements Shelf<K> {

    private final ToIntFunction<K> maxStack;
    private final Map<K, Long> items = new LinkedHashMap<>();
    private int cases;

    public LockerStorage(int cases, ToIntFunction<K> maxStack) {
        this.cases = cases;
        this.maxStack = maxStack;
    }

    public void setCases(int n) {
        cases = n;
    }

    public int cases() {
        return cases;
    }

    public long used() {
        return items.values().stream().mapToLong(Long::longValue).sum();
    }

    public void clear() {
        items.clear();
    }

    @Override
    public long count(K key) {
        return items.getOrDefault(key, 0L);
    }

    @Override
    public long insert(K key, long n) {
        long add = maxStack.applyAsInt(key) != 1 ? 0 : Math.min(n, cases - used());
        if (add <= 0) {
            return 0;
        }
        items.merge(key, add, Long::sum);
        return add;
    }

    @Override
    public long extract(K key, long n) {
        long out = Math.min(Math.max(0, n), count(key));
        if (out > 0) {
            items.computeIfPresent(key, (k, v) -> v == out ? null : v - out);
        }
        return out;
    }

    @Override
    public long forceInsert(K key, long n) {
        if (n > 0) {
            items.merge(key, n, Long::sum);
        }
        return 0;
    }

    @Override
    public boolean wants(K key) {
        return maxStack.applyAsInt(key) == 1;
    }

    /** Dernier objet rangé : celui que prend la main. */
    public K last() {
        K k = null;
        for (K x : items.keySet()) {
            k = x;
        }
        return k;
    }

    @Override
    public LockerStorage<K> copy() {
        LockerStorage<K> c = new LockerStorage<>(cases, maxStack);
        c.items.putAll(items);
        return c;
    }

    @Override
    public boolean isEmpty() {
        return items.isEmpty();
    }

    @Override
    public void each(ObjLongConsumer<K> to) {
        items.forEach(to::accept);
    }
}
