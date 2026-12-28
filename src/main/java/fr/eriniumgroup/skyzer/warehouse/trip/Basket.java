package fr.eriniumgroup.skyzer.warehouse.trip;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Panier qu'un joueur garde sous un nom, pour le redemander d'un clic (S17). */
public record Basket(String name, Map<ItemKey, Long> items) {

    /** Paniers par joueur, et objets par panier. */
    public static final int MAX = 8, MAX_ITEMS = 18, NAME = 16;

    public Basket {
        items = Collections.unmodifiableMap(new LinkedHashMap<>(items));
    }

    static ListTag write(Map<ItemKey, Long> items) {
        ListTag l = new ListTag();
        items.forEach((k, n) -> l.add(k.save(n)));
        return l;
    }

    /** Un objet dont le mod est parti disparaît du panier. */
    static Map<ItemKey, Long> read(ListTag l) {
        Map<ItemKey, Long> m = new LinkedHashMap<>();
        for (Tag t : l) {
            ItemKey k = ItemKey.load((CompoundTag) t);
            if (k != null && ((CompoundTag) t).getLong("Count") > 0) {
                m.put(k, ((CompoundTag) t).getLong("Count"));
            }
        }
        return m;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("Name", name);
        t.put("Items", write(items));
        return t;
    }

    public static Basket load(CompoundTag t) {
        return new Basket(t.getString("Name"), read(t.getList("Items", Tag.TAG_COMPOUND)));
    }
}
