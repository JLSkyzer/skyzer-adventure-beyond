package fr.eriniumgroup.skyzer.warehouse;

import net.minecraft.nbt.CompoundTag;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Ce qu'un joueur a réglé pour un objet dans son Entrepôt (S8.4, S8.5) : une quantité à toujours garder, ou l'interdiction de le
 * prendre pour fabriquer.
 *
 * @param store un bloc de l'Entrepôt : il dit à quel réseau appartient la règle
 * @param min   0 : pas de minimum
 */
public record Rule(UUID store, UUID player, String playerName, ItemKey key, long min, boolean banned) {

    Rule at(UUID other) {
        return new Rule(other, player, playerName, key, min, banned);
    }

    CompoundTag save() {
        CompoundTag t = key.save(min);
        t.putUUID("Store", store);
        t.putUUID("Player", player);
        t.putString("Name", playerName);
        t.putBoolean("Banned", banned);
        return t;
    }

    @Nullable
    static Rule load(CompoundTag t) {
        ItemKey k = ItemKey.load(t);
        return k == null ? null : new Rule(t.getUUID("Store"), t.getUUID("Player"), t.getString("Name"), k, t.getLong("Count"), t.getBoolean("Banned"));
    }
}
