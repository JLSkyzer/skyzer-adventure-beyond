package fr.eriniumgroup.skyzer.warehouse.remote;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

/**
 * Demande faite à un Entrepôt endormi : elle part à son réveil.
 *
 * @param store  Terminal d'enregistrement
 * @param remote Terminal distant qui attend l'objet ; {@code null} : à fabriquer
 * @param at     date de la demande, en millisecondes
 */
public record Pending(UUID id, UUID store, UUID player, String name, ItemKey key, long count, @Nullable UUID remote, long at) {

    public Pending movedTo(UUID other) {
        return new Pending(id, other, player, name, key, count, remote, at);
    }

    public CompoundTag save() {
        CompoundTag t = key.save(count);
        t.putUUID("Id", id);
        t.putUUID("Store", store);
        t.putUUID("Player", player);
        t.putString("Name", name);
        t.putLong("At", at);
        if (remote != null) {
            t.putUUID("Remote", remote);
        }
        return t;
    }

    @Nullable
    public static Pending load(CompoundTag t) {
        ItemKey k = ItemKey.load(t);
        return k == null ? null : new Pending(t.getUUID("Id"), t.getUUID("Store"), t.getUUID("Player"), t.getString("Name"), k, t.getLong("Count"),
                t.hasUUID("Remote") ? t.getUUID("Remote") : null, t.contains("At") ? t.getLong("At") : System.currentTimeMillis());
    }
}
