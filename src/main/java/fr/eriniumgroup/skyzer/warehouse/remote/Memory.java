package fr.eriniumgroup.skyzer.warehouse.remote;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * Dernier état connu d'un Entrepôt : ce qu'on en montre quand il dort.
 *
 * @param at heure réelle, en millisecondes
 */
public record Memory(Map<ItemKey, Long> stock, long at) {

    /** Types gardés au plus, les plus nombreux d'abord. */
    private static final int MAX = 1500;

    public Memory {
        stock = Map.copyOf(stock);
    }

    public static Memory of(Map<ItemKey, Long> stock, long at) {
        if (stock.size() <= MAX) {
            return new Memory(stock, at);
        }
        Map<ItemKey, Long> top = new LinkedHashMap<>();
        stock.entrySet().stream().sorted(Map.Entry.<ItemKey, Long>comparingByValue(Comparator.reverseOrder())).limit(MAX).forEach(e -> top.put(e.getKey(), e.getValue()));
        return new Memory(top, at);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putLong("At", at);
        ListTag l = new ListTag();
        stock.forEach((k, n) -> l.add(k.save(n)));
        t.put("Stock", l);
        return t;
    }

    public static Memory load(CompoundTag t) {
        Map<ItemKey, Long> m = new LinkedHashMap<>();
        for (Tag x : t.getList("Stock", Tag.TAG_COMPOUND)) {
            ItemKey k = ItemKey.load((CompoundTag) x);
            if (k != null) {
                m.put(k, ((CompoundTag) x).getLong("Count"));
            }
        }
        return new Memory(m, t.getLong("At"));
    }
}
