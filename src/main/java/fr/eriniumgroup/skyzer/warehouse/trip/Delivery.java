package fr.eriniumgroup.skyzer.warehouse.trip;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Objets posés au Terminal de dépôt pour un Contrat, pas encore remis. */
public record Delivery(UUID contract, UUID player, UUID store, ItemKey key, long count) {

    public CompoundTag save() {
        CompoundTag t = key.save(count);
        t.putUUID("Contract", contract);
        t.putUUID("Player", player);
        t.putUUID("Store", store);
        return t;
    }

    @Nullable
    public static Delivery load(CompoundTag t) {
        ItemKey k = ItemKey.load(t);
        return k == null || !t.hasUUID("Contract") || !t.hasUUID("Player") || !t.hasUUID("Store") ? null
                : new Delivery(t.getUUID("Contract"), t.getUUID("Player"), t.getUUID("Store"), k, t.getLong("Count"));
    }
}
