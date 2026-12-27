package fr.eriniumgroup.skyzer.warehouse.net;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;

import java.util.LinkedHashMap;
import java.util.Map;

/** Compter, poser et prendre par type dans un bac de vraies cases. */
public final class Bins {

    private Bins() {}

    public static Map<ItemKey, Long> content(ItemStackHandler bin) {
        Map<ItemKey, Long> m = new LinkedHashMap<>();
        for (int i = 0; i < bin.getSlots(); i++) {
            ItemStack s = bin.getStackInSlot(i);
            if (!s.isEmpty()) {
                m.merge(ItemKey.of(s), (long) s.getCount(), Long::sum);
            }
        }
        return m;
    }

    public static long count(ItemStackHandler bin, ItemKey key) {
        long n = 0;
        for (int i = 0; i < bin.getSlots(); i++) {
            n += key.matches(bin.getStackInSlot(i)) ? bin.getStackInSlot(i).getCount() : 0;
        }
        return n;
    }

    /** Place une fois arrivé ce qui est déjà promis. */
    public static long room(ItemStackHandler bin, ItemKey key, long wanted, Map<ItemKey, Long> coming) {
        int free = 0;
        long partial = 0;
        for (int i = 0; i < bin.getSlots(); i++) {
            ItemStack s = bin.getStackInSlot(i);
            free += s.isEmpty() ? 1 : 0;
            partial += key.matches(s) ? Math.max(0, key.maxStack() - s.getCount()) : 0;
        }
        for (Map.Entry<ItemKey, Long> e : coming.entrySet()) {
            long n = e.getValue();
            if (e.getKey().equals(key)) {
                long into = Math.min(n, partial);
                partial -= into;
                n -= into;
            }
            long slots = (n + e.getKey().maxStack() - 1) / e.getKey().maxStack();
            free -= (int) slots;
            partial += e.getKey().equals(key) ? slots * key.maxStack() - n : 0;
        }
        return Math.min(wanted, Math.max(0, partial + (long) Math.max(0, free) * key.maxStack()));
    }

    /** Pose, en complétant d'abord les piles ; rend ce qui n'a pas de place. */
    public static long put(ItemStackHandler bin, ItemKey key, long n) {
        long left = n;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < bin.getSlots() && left > 0; i++) {
                ItemStack s = bin.getStackInSlot(i);
                if (pass == 0 ? key.matches(s) && s.getCount() < key.maxStack() : s.isEmpty()) {
                    int add = (int) Math.min(left, key.maxStack() - s.getCount());
                    bin.setStackInSlot(i, key.stack(s.getCount() + add));
                    left -= add;
                }
            }
        }
        return left;
    }

    /** Prend, dernières cases d'abord ; rend ce qui a été pris. */
    public static long take(ItemStackHandler bin, ItemKey key, long n) {
        long left = n;
        for (int i = bin.getSlots() - 1; i >= 0 && left > 0; i--) {
            ItemStack s = bin.getStackInSlot(i);
            if (key.matches(s)) {
                int out = (int) Math.min(left, s.getCount());
                bin.setStackInSlot(i, out == s.getCount() ? ItemStack.EMPTY : key.stack(s.getCount() - out));
                left -= out;
            }
        }
        return n - left;
    }
}
