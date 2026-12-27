package fr.eriniumgroup.skyzer.warehouse.rack;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.ObjLongConsumer;
import java.util.function.ToIntFunction;

/**
 * Contenu d'un Rack compacteur : une seule matière, un seul compte, plusieurs formes. Le compte est tenu dans la plus petite
 * forme ; une forme n'est disponible que si le compte en contient une entière.
 *
 * <p>La matière est choisie à la main et le reste, même vide : un robot ne la choisit jamais.
 */
public final class CompactStorage<K> implements Shelf<K> {

    /** Une forme et ce qu'elle vaut dans la plus petite. */
    public record Form<K>(K key, long units) {}

    private final Function<K, List<Form<K>>> chains;
    private final ToIntFunction<K> maxStack;
    private int stacks;
    private List<Form<K>> forms = List.of();
    private long units;

    /**
     * @param stacks piles de la plus grande forme
     * @param chains formes d'une matière, de la plus petite (1) à la plus grande ; moins de deux : elle ne se compacte pas
     */
    public CompactStorage(int stacks, ToIntFunction<K> maxStack, Function<K, List<Form<K>>> chains) {
        this.stacks = stacks;
        this.maxStack = maxStack;
        this.chains = chains;
    }

    public void setStacks(int n) {
        stacks = n;
    }

    public List<Form<K>> forms() {
        return forms;
    }

    public long units() {
        return units;
    }

    /** Choisit la matière d'un compacteur qui n'en a pas ; faux si cet objet ne se compacte pas. */
    public boolean choose(K key) {
        if (forms.isEmpty()) {
            List<Form<K>> of = chains.apply(key);
            forms = of.size() < 2 ? List.of() : List.copyOf(of);
        }
        return size(forms, key) > 0;
    }

    /** Rend le compacteur à n'importe quelle matière ; faux s'il n'est pas vide. */
    public boolean release() {
        if (units > 0 || forms.isEmpty()) {
            return false;
        }
        forms = List.of();
        return true;
    }

    /** Relecture : les formes enregistrées avec le bloc font foi, même si les recettes ont changé. */
    public void set(List<Form<K>> saved, long n) {
        forms = List.copyOf(saved);
        units = forms.isEmpty() ? 0 : Math.max(0, n);
    }

    private long size(List<Form<K>> in, K key) {
        for (Form<K> f : in) {
            if (f.key().equals(key)) {
                return f.units();
            }
        }
        return 0;
    }

    private long capacity(List<Form<K>> of) {
        Form<K> top = of.get(of.size() - 1);
        return top.units() * maxStack.applyAsInt(top.key()) * stacks;
    }

    @Override
    public long count(K key) {
        long u = size(forms, key);
        return u == 0 ? 0 : units / u;
    }

    @Override
    public long insert(K key, long n) {
        long u = size(forms, key);
        if (n <= 0 || u == 0) {
            return 0;
        }
        long add = Math.min(n, Math.max(0, capacity(forms) - units) / u);
        units += add * u;
        return add;
    }

    @Override
    public long extract(K key, long n) {
        long out = Math.min(Math.max(0, n), count(key));
        units -= out * size(forms, key);
        return out;
    }

    @Override
    public long forceInsert(K key, long n) {
        choose(key);
        long left = n - insert(key, n);
        long u = size(forms, key);
        if (left > 0 && u > 0) {
            units += left * u;
            return 0;
        }
        return left;
    }

    @Override
    public boolean holds(K key) {
        return size(forms, key) > 0;
    }

    @Override
    public CompactStorage<K> copy() {
        CompactStorage<K> c = new CompactStorage<>(stacks, maxStack, chains);
        c.forms = forms;
        c.units = units;
        return c;
    }

    @Override
    public boolean isEmpty() {
        return units == 0;
    }

    @Override
    public void each(ObjLongConsumer<K> to) {
        for (Form<K> f : forms) {
            if (units >= f.units()) {
                to.accept(f.key(), units / f.units());
            }
        }
    }

    /** Une forme promise en retire autant aux autres. */
    @Override
    public long free(K key, Map<K, Long> promised) {
        long u = size(forms, key);
        if (u == 0) {
            return 0;
        }
        long left = units;
        for (Form<K> f : forms) {
            left -= promised.getOrDefault(f.key(), 0L) * f.units();
        }
        return Math.max(0, left) / u;
    }
}
