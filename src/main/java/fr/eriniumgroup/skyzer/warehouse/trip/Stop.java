package fr.eriniumgroup.skyzer.warehouse.trip;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Un arrêt de tournée.
 *
 * @param take vrai : prendre dans ce bloc ; faux : y poser
 */
public record Stop(UUID store, ItemKey key, long count, boolean take) {

    public Stop withCount(long n) {
        return new Stop(store, key, n, take);
    }

    public CompoundTag save() {
        CompoundTag t = key.save(count);
        t.putUUID("Store", store);
        t.putBoolean("Take", take);
        return t;
    }

    @Nullable
    public static Stop load(CompoundTag t) {
        ItemKey k = ItemKey.load(t);
        return k == null || !t.hasUUID("Store") ? null : new Stop(t.getUUID("Store"), k, t.getLong("Count"), t.getBoolean("Take"));
    }
}
